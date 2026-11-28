import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  templateUrl: './app.html',
})
export class App {
  /** Mueve el foco al contenido principal sin cambiar la URL (el router usa <base href>). */
  saltar(evento: Event): void {
    evento.preventDefault();
    document.getElementById('contenido')?.focus();
  }
}
