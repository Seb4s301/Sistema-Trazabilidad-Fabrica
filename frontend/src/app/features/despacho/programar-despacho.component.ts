import { Component, EventEmitter, Input, OnChanges, Output, inject, ChangeDetectionStrategy } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { Despacho, DespachosService, DespachoRequest, LoteDisponible } from '../../core/services/despachos.service';
type Seleccion = LoteDisponible & { seleccionado: boolean; completo: boolean; cantidad: number };
@Component({
    selector: 'app-programar-despacho', imports: [FormsModule], styleUrls: ['../../shared/modal.scss'], changeDetection: ChangeDetectionStrategy.Eager,
 template: `
<div class="modal-backdrop" role="dialog" aria-modal="true" (click)="cerrar()">
  <section class="modal-panel" style="max-width:850px" (click)="$event.stopPropagation()">
    <header class="modal-header"><h2 class="modal-title">{{ despacho ? 'Editar despacho' : 'Programar despacho' }}</h2><button class="modal-close" (click)="cerrar()">×</button></header>
    <form class="modal-body" (ngSubmit)="guardar()" #form="ngForm">
      @if (error) {
        <div class="alert alert-danger" role="alert">{{ error }}</div>
      }
      <div class="row g-3">
        <label class="col-md-6">Cliente<input class="form-control" name="cliente" [(ngModel)]="datos.cliente" required maxlength="150"></label>
        <label class="col-md-6">Destino<input class="form-control" name="destino" [(ngModel)]="datos.destino" required maxlength="200"></label>
        <label class="col-md-6">Vehículo / placa<input class="form-control" name="vehiculo" [(ngModel)]="datos.vehiculo" required maxlength="50"></label>
        <label class="col-md-6">Conductor<input class="form-control" name="conductor" [(ngModel)]="datos.conductor" required maxlength="100"></label>
        <label class="col-md-6">Fecha de salida<input class="form-control" name="salida" type="date" [(ngModel)]="datos.fechaSalida" required></label>
        <label class="col-md-6">Hora de salida<input class="form-control" name="horaSalida" type="time" [(ngModel)]="datos.horaSalida" required></label>
        <label class="col-md-6">Fecha de entrega prevista<input class="form-control" name="entrega" type="date" [(ngModel)]="datos.fechaEntregaEstimada" [min]="datos.fechaSalida" required></label>
        <label class="col-md-6">Hora de entrega prevista<input class="form-control" name="horaEntrega" type="time" [(ngModel)]="datos.horaEntregaEstimada" required></label>
        <div class="col-12">
          <label for="guia-remision" class="form-label">Guía de remisión (PDF)</label>
          <input id="guia-remision" class="form-control" type="file" accept="application/pdf,.pdf" (change)="seleccionarGuia($event)" [disabled]="guardando || leyendoGuia" aria-describedby="guia-ayuda">
          <small id="guia-ayuda" class="text-muted">Hasta 5 MB. {{ despacho?.guiaRemisionNombre ? 'Puedes conservar la guía actual o reemplazarla.' : 'Adjunta la guía para guardar el despacho.' }}</small>
          @if (datos.guiaRemision || despacho?.guiaRemisionNombre) {
            <p class="mt-2 mb-0">Archivo: {{ datos.guiaRemision?.nombre || despacho?.guiaRemisionNombre }}</p>
          }
          @if (leyendoGuia) {
            <p class="mt-2 mb-0" role="status">Leyendo PDF…</p>
          }
          @if (errorGuia) {
            <p class="text-danger mt-2 mb-0" role="alert">{{ errorGuia }}</p>
          }
        </div>
      </div>
      <h3 class="h6 mt-4">Lotes aprobados</h3><p>Selecciona cada lote y elige el lote completo o una cantidad parcial. Las unidades quedan reservadas al guardar.</p>
      @if (cargando) {
        <p>Consultando disponibilidad…</p>
        }@if (!cargando && !lotes.length) {
        <p>No hay lotes disponibles. Completa su aprobación de Calidad en Producción.</p>
      }
      @for (l of lotes; track l; let i = $index) {
        <div class="border rounded p-3 mb-2">
          <label><input type="checkbox" [name]="'lote'+i" [(ngModel)]="l.seleccionado"> <strong>{{ l.codigo }}</strong> · {{ l.modelo }} · {{ l.disponibles }} disponibles de {{ l.unidades }}</label>
          @if (l.seleccionado) {
            <div class="d-flex gap-2 mt-2">
              <select class="form-select" [name]="'modo'+i" [(ngModel)]="l.completo" (ngModelChange)="cambiarModo(l)">
                <option [ngValue]="false">Cantidad parcial</option><option [ngValue]="true" [disabled]="l.disponibles < l.unidades">Lote completo</option>
              </select>
              <input class="form-control" style="max-width:140px" type="number" [name]="'cantidad'+i" [(ngModel)]="l.cantidad" [readonly]="l.completo" min="1" [max]="l.disponibles" step="1" aria-label="Cantidad del lote">
            </div>
          }
        </div>
      }
      <footer class="modal-footer flex-wrap"><span>{{ total }} unidades seleccionadas</span><button class="btn btn-outline-dark" type="button" (click)="cerrar()" [disabled]="guardando">Cancelar</button><button class="btn btn-ld-gold" type="submit" [disabled]="guardando || cargando || !form.valid || !valido">{{ guardando ? 'Guardando…' : 'Guardar despacho' }}</button></footer>
    </form></section>
  </div>`
})
export class ProgramarDespachoComponent implements OnChanges {
 private servicio = inject(DespachosService);
 @Input() despacho: Despacho | null = null;
 @Output() cerrado = new EventEmitter<void>(); @Output() guardado = new EventEmitter<void>();
 datos: DespachoRequest = this.vacios(); lotes: Seleccion[] = []; cargando = false; guardando = false; error = ''; private huella = '';
 leyendoGuia = false; errorGuia = '';
 private vacios(): DespachoRequest { const hoy = new Date(); const fecha = [hoy.getFullYear(), String(hoy.getMonth()+1).padStart(2,'0'), String(hoy.getDate()).padStart(2,'0')].join('-'); return { solicitudId: crypto.randomUUID(), cliente: '', destino: '', vehiculo: '', conductor: '', fechaSalida: fecha, fechaEntregaEstimada: fecha, horaSalida: '', horaEntregaEstimada: '', lotes: [] }; }
 ngOnChanges(): void {
  this.datos = this.vacios(); this.huella = ''; this.error = ''; this.cargando = true;
  if (this.despacho) Object.assign(this.datos, { cliente: this.despacho.cliente, destino: this.despacho.destino, vehiculo: this.despacho.vehiculo, conductor: this.despacho.conductor, fechaSalida: this.despacho.fecha_salida, fechaEntregaEstimada: this.despacho.fecha_entrega_estimada, horaSalida: this.despacho.horaSalida || '', horaEntregaEstimada: this.despacho.horaEntregaEstimada || '' });
  this.servicio.disponibles().subscribe({ next: disponibles => {
   const mapa = new Map(disponibles.map(l => [l.id, { ...l, seleccionado: false, completo: false, cantidad: 1 }]));
   for (const a of this.despacho?.lotes || []) {
    const l = mapa.get(a.loteId) || { id: a.loteId, codigo: a.codigo, modelo: a.modelo, orden: '', unidades: a.unidades, disponibles: 0, seleccionado: false, completo: false, cantidad: 1 };
    l.disponibles += a.cantidad; l.seleccionado = true; l.cantidad = a.cantidad; l.completo = a.cantidad === l.unidades; mapa.set(l.id, l);
   }
   this.lotes = [...mapa.values()]; this.cargando = false;
  }, error: () => { this.error = 'No se pudo consultar la disponibilidad.'; this.cargando = false; } });
 }
 cambiarModo(l: Seleccion): void { l.cantidad = l.completo ? l.unidades : Math.min(l.cantidad, l.disponibles); }
 get total(): number { return this.lotes.filter(l => l.seleccionado).reduce((s,l) => s + (Number(l.cantidad) || 0), 0); }
 get valido(): boolean { const lista = this.lotes.filter(l => l.seleccionado); return !this.leyendoGuia && !this.errorGuia && !!(this.datos.guiaRemision || this.despacho?.guiaRemisionNombre) && !!this.datos.horaSalida && !!this.datos.horaEntregaEstimada && lista.length > 0 && lista.every(l => Number.isInteger(l.cantidad) && l.cantidad > 0 && l.cantidad <= l.disponibles && (!l.completo || l.cantidad === l.unidades)); }
 async seleccionarGuia(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement;
  const archivo = input.files?.[0];
  if (!archivo) return;
  this.errorGuia = ''; this.datos.guiaRemision = undefined;
  if (!archivo.name.toLowerCase().endsWith('.pdf') || archivo.name.length > 200 || archivo.size > 5 * 1024 * 1024 || archivo.size < 5) {
   this.errorGuia = 'Selecciona un archivo PDF de hasta 5 MB y con un nombre de hasta 200 caracteres.'; input.value = ''; return;
  }
  this.leyendoGuia = true;
  try {
   const cabecera = new TextDecoder().decode(await archivo.slice(0, 5).arrayBuffer());
   if (cabecera !== '%PDF-') throw new Error('PDF inválido');
   const contenidoBase64 = await new Promise<string>((resolve, reject) => {
    const lector = new FileReader(); lector.onload = () => resolve(String(lector.result).split(',')[1]); lector.onerror = () => reject(lector.error); lector.readAsDataURL(archivo);
   });
   this.datos.guiaRemision = { nombre: archivo.name, contenidoBase64 };
  } catch { this.errorGuia = 'No se pudo leer el PDF. Selecciona un archivo PDF válido.'; input.value = ''; }
  finally { this.leyendoGuia = false; }
 }
 cerrar(): void { if (!this.guardando) this.cerrado.emit(); }
 guardar(): void {
  if (this.guardando || !this.valido) return;
  if (new Date(`${this.datos.fechaEntregaEstimada}T${this.datos.horaEntregaEstimada}`).getTime() < new Date(`${this.datos.fechaSalida}T${this.datos.horaSalida}`).getTime()) {
   this.error = 'La entrega prevista no puede ser anterior a la salida.'; return;
  }
  const datos = { ...this.datos, lotes: this.lotes.filter(l => l.seleccionado).map(l => ({ loteId: l.id, cantidad: l.cantidad })) };
  const huella = JSON.stringify({ ...datos, solicitudId: undefined });
  if (this.huella && this.huella !== huella) datos.solicitudId = crypto.randomUUID();
  this.datos.solicitudId = datos.solicitudId; this.huella = huella; this.guardando = true; this.error = '';
  const peticion = this.despacho ? this.servicio.editar(this.despacho.codigo, datos) : this.servicio.crear(datos);
  peticion.subscribe({ next: () => { this.guardando = false; this.guardado.emit(); }, error: e => { this.guardando = false; this.error = e?.error?.mensaje || 'No se pudo guardar. Puedes reintentar sin duplicar el despacho.'; } });
 }
}
