#!/usr/bin/env node
// Medicion de rendimiento (Node 18+, sin dependencias).
//   node perf/registro-load.mjs [--mode=post|get] [--rps=30] [--duration=60] [--base=http://localhost:8080]
// post: registra INSTALACION nuevas (id_evento unico) en precintos distintos sin eventos (indices >= 200000).
// get:  consulta precintos con cadena (indices < 200000). Meta: p95 <= 300 ms (post) o 200 ms (get).
import { randomUUID } from 'node:crypto';
import { performance } from 'node:perf_hooks';

const args = Object.fromEntries(
  process.argv.slice(2).map((a) => a.replace(/^--/, '').split('=')).map(([k, v]) => [k, v ?? 'true']),
);
const mode = args.mode ?? 'post';
const rps = Number(args.rps ?? 30);
const duration = Number(args.duration ?? 60);
const base = args.base ?? 'http://localhost:8080';
const conEventos = Number(args['con-eventos'] ?? 200000);
const meta = mode === 'post' ? 300 : 200;
const total = rps * duration;

function serial(i) {
  const digitos = String(30_000_000 + i).padStart(8, '0');
  const suma = [...digitos].reduce((acc, d) => acc + Number(d), 0);
  return `PR${digitos}${suma % 10}`;
}

const headers = { 'X-Usuario': 'INS-PERF', 'X-Rol': 'INSPECTOR', 'Content-Type': 'application/json' };

function colombia(date) {
  return new Date(date.getTime() - 5 * 3600 * 1000).toISOString().slice(0, 19) + '-05:00';
}

async function disparar(k) {
  const inicio = performance.now();
  let status = 0;
  try {
    let res;
    if (mode === 'post') {
      const body = {
        id_evento: randomUUID(), tipo: 'INSTALACION', fecha_hora_evento: colombia(new Date(Date.now() - 60_000)),
        origen: 'TAB-001', placa: 'ABC123', contenedor: 'MSKU4821736', cedula_conductor: '1094482317',
      };
      res = await fetch(`${base}/api/v1/precintos/${serial(conEventos + k)}/eventos`, { method: 'POST', headers, body: JSON.stringify(body) });
    } else {
      res = await fetch(`${base}/api/v1/precintos/${serial(Math.floor(Math.random() * conEventos))}`, { headers });
    }
    status = res.status;
    await res.arrayBuffer();
  } catch {
    status = 0;
  }
  return { ms: performance.now() - inicio, status };
}

async function esperarCarga() {
  // El perfil perf precarga datos al arrancar; se espera a que el ultimo precinto con eventos responda 200.
  const ultimo = serial(conEventos - 1);
  for (let intento = 0; intento < 600; intento++) {
    try {
      const res = await fetch(`${base}/api/v1/precintos/${ultimo}`, { headers });
      if (res.status === 200 && (await res.json()).eventos.length > 0) return;
    } catch { /* el servidor aun no responde */ }
    await new Promise((r) => setTimeout(r, 1000));
  }
  throw new Error('El backend no termino de cargar los datos (perfil perf).');
}

function percentil(ordenados, p) {
  return ordenados[Math.min(ordenados.length - 1, Math.ceil((p / 100) * ordenados.length) - 1)];
}

await esperarCarga();
console.log(`Modo ${mode}: ${rps} solicitudes/s durante ${duration} s (${total} solicitudes) contra ${base}`);
const pendientes = [];
const t0 = performance.now();
for (let k = 0; k < total; k++) {
  const espera = t0 + (k * 1000) / rps - performance.now();
  if (espera > 0) await new Promise((r) => setTimeout(r, espera));
  pendientes.push(disparar(k));
}
const resultados = await Promise.all(pendientes);
const tiempos = resultados.map((r) => r.ms).sort((a, b) => a - b);
const estados = {};
for (const r of resultados) estados[r.status] = (estados[r.status] ?? 0) + 1;
const p95 = percentil(tiempos, 95);
console.log(`p50=${percentil(tiempos, 50).toFixed(1)} ms  p95=${p95.toFixed(1)} ms  p99=${percentil(tiempos, 99).toFixed(1)} ms  max=${tiempos.at(-1).toFixed(1)} ms`);
console.log('Estados HTTP:', JSON.stringify(estados));
const errores = resultados.filter((r) => ![200, 201].includes(r.status)).length;
console.log(`Errores: ${errores}. Meta p95 <= ${meta} ms: ${p95 <= meta ? 'CUMPLE' : 'NO CUMPLE'}`);
process.exit(p95 <= meta && errores === 0 ? 0 : 1);
