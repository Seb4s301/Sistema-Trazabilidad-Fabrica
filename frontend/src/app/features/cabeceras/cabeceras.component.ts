import { Component, OnDestroy, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import {
  CabecerasService, EstadoCabecera, ESTADOS_CABECERA, MAX_FOTO_BYTES, TableroCabeceras, TrabajoCabecera
} from '../../core/services/cabeceras.service';

/**
 * Tablero de cabeceras: la encargada asigna y sube la foto que el trabajador mandó al grupo;
 * supervisora/gerente compara la foto con la medida y el material pedidos y aprueba o rechaza.
 */
@Component({
  selector: 'app-cabeceras',
  imports: [CommonModule, FormsModule],
  templateUrl: './cabeceras.component.html',
  styleUrls: ['./cabeceras.component.scss', '../../shared/modal.scss'],
  changeDetection: ChangeDetectionStrategy.Eager
})
export class CabecerasComponent implements OnInit, OnDestroy {
  private servicio = inject(CabecerasService);
  readonly auth = inject(AuthService);

  readonly estados = ESTADOS_CABECERA;
  estadoActivo: EstadoCabecera = this.auth.puedeVerificarCabeceras() && !this.auth.puedeAsignarCabeceras() ? 'en_revision' : 'por_asignar';
  datos: TableroCabeceras | null = null;
  busqueda = '';
  cargando = false; accion = false; error = ''; mensaje = '';

  /** Selección de trabajador por tarjeta (asignar / reasignar). */
  seleccion: Record<string, string> = {};

  /** Modal de verificación / historial de fotos. */
  revision: TrabajoCabecera | null = null;
  fotoUrl = ''; fotoActual = ''; cargandoFoto = false; nota = '';

  ngOnInit(): void { this.cargar(); }
  ngOnDestroy(): void { this.liberarFoto(); }

  get puedeAsignar(): boolean { return this.auth.puedeAsignarCabeceras(); }
  get puedeVerificar(): boolean { return this.auth.puedeVerificarCabeceras(); }

  get trabajos(): TrabajoCabecera[] {
    const q = this.busqueda.trim().toLowerCase();
    return (this.datos?.trabajos ?? []).filter(t => t.estado === this.estadoActivo)
      .filter(t => !q || [t.orden, t.modelo, t.material, t.medida, t.trabajador ?? ''].some(v => v.toLowerCase().includes(q)));
  }

  cargar(): void {
    this.cargando = true; this.error = '';
    this.servicio.tablero().subscribe({
      next: d => {
        this.datos = d; this.cargando = false;
        d.trabajos.forEach(t => this.seleccion[t.id] = t.trabajadorId ?? '');
      },
      error: () => { this.cargando = false; this.error = 'No se pudo cargar el tablero de cabeceras.'; }
    });
  }

  asignar(t: TrabajoCabecera): void {
    const trabajadorId = this.seleccion[t.id];
    if (this.accion || !trabajadorId || trabajadorId === t.trabajadorId) return;
    this.ejecutar(this.servicio.asignar(t.id, trabajadorId), (t.trabajadorId ? 'Cabecera reasignada a ' : 'Cabecera asignada a ')
      + this.nombreTrabajador(trabajadorId) + '.');
  }

  subirFoto(t: TrabajoCabecera, evento: Event): void {
    const input = evento.target as HTMLInputElement;
    const archivo = input.files?.[0];
    input.value = '';
    if (!archivo || this.accion) return;
    if (!['image/jpeg', 'image/png'].includes(archivo.type) || archivo.size > MAX_FOTO_BYTES) {
      this.error = 'La foto debe ser JPG o PNG de hasta 5 MB.'; this.mensaje = ''; return;
    }
    const lector = new FileReader();
    lector.onload = () => {
      const base64 = String(lector.result).split(',')[1] ?? '';
      this.ejecutar(this.servicio.subirFoto(t.id, archivo.name, base64), 'Foto de ' + t.orden + ' enviada a verificación.');
    };
    lector.onerror = () => { this.error = 'No se pudo leer la foto.'; };
    lector.readAsDataURL(archivo);
  }

  abrirRevision(t: TrabajoCabecera): void {
    this.revision = t; this.nota = ''; this.error = ''; this.mensaje = '';
    const pendiente = t.fotos.find(f => f.resultado === 'pendiente') ?? t.fotos[0];
    if (pendiente) this.verFoto(pendiente.id);
  }

  verFoto(id: string): void {
    this.liberarFoto(); this.fotoActual = id; this.cargandoFoto = true;
    this.servicio.foto(id).subscribe({
      next: blob => { this.fotoUrl = URL.createObjectURL(blob); this.cargandoFoto = false; },
      error: () => { this.cargandoFoto = false; this.error = 'No se pudo cargar la foto.'; }
    });
  }

  cerrarRevision(): void { this.revision = null; this.liberarFoto(); }

  verificar(resultado: 'aprobado' | 'rechazado'): void {
    const t = this.revision;
    if (!t || this.accion) return;
    if (resultado === 'rechazado' && !this.nota.trim()) { this.error = 'Indica qué está mal para que el trabajador lo corrija.'; return; }
    this.ejecutar(this.servicio.verificar(t.id, resultado, this.nota.trim()),
      resultado === 'aprobado' ? 'Cabecera de ' + t.orden + ' aprobada; ya figura en comisiones.' : 'Foto rechazada; la cabecera vuelve a ' + (t.trabajador ?? 'su trabajador') + '.',
      () => this.cerrarRevision());
  }

  etiquetaResultado(r: string): string { return r === 'pendiente' ? 'Pendiente' : r === 'aprobado' ? 'Aprobada' : 'Rechazada'; }
  monto(v?: number | null): string { return v == null ? '—' : '$' + v.toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 }); }

  private nombreTrabajador(id: string): string { return this.datos?.trabajadores.find(w => w.id === id)?.nombre ?? ''; }

  private ejecutar(peticion: import('rxjs').Observable<unknown>, exito: string, despues?: () => void): void {
    this.accion = true; this.error = ''; this.mensaje = '';
    peticion.subscribe({
      next: () => { this.accion = false; this.mensaje = exito; despues?.(); this.cargar(); },
      error: e => { this.accion = false; this.error = e?.error?.mensaje || 'No se pudo completar la acción.'; }
    });
  }

  private liberarFoto(): void {
    if (this.fotoUrl) URL.revokeObjectURL(this.fotoUrl);
    this.fotoUrl = ''; this.fotoActual = '';
  }
}
