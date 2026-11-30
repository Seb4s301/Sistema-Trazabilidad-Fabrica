import { AfterViewInit, ChangeDetectionStrategy, Component, ElementRef, Input, OnChanges, OnDestroy, ViewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import * as L from 'leaflet';
import { UbicacionDespacho } from '../../core/services/despachos.service';

/**
 * Mapa (Leaflet + OpenStreetMap) con la última ubicación que compartió el conductor.
 * No es seguimiento en tiempo real: muestra un punto y cuándo se registró.
 */
@Component({
  selector: 'app-mapa-ubicacion',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    @if (ubicacion) {
      <div #mapa class="mapa" role="img" [attr.aria-label]="'Mapa con la última ubicación del pedido rumbo a ' + destino"></div>
      <p class="mapa-nota">
        Última ubicación: <strong>{{ hace }}</strong> ({{ ubicacion.registradaEn | date:'dd/MM HH:mm' }})
        @if (ubicacion.registradaPor) { · por {{ ubicacion.registradaPor }} }
        @if (ubicacion.precision) { · precisión ±{{ ubicacion.precision }} m }
        <br><span class="aviso">No es en tiempo real: se actualiza cada vez que el conductor comparte su ubicación.</span>
      </p>
    } @else {
      <p class="mapa-vacio">El conductor aún no compartió su ubicación.</p>
    }
  `,
  styles: [`
    .mapa { height: 260px; border-radius: 10px; border: 1px solid #e3e3e3; z-index: 0; }
    .mapa-nota { margin: .5rem 0 1rem; font-size: .8125rem; color: #555; }
    .aviso { color: #888; }
    .mapa-vacio { margin: 0 0 1rem; padding: .75rem; border: 1px dashed #d0d0d0; border-radius: 8px; color: #777; font-size: .875rem; text-align: center; }
    :host ::ng-deep .marcador-pedido span {
      display: block; width: 18px; height: 18px; border-radius: 50%;
      background: #D4A935; border: 3px solid #fff; box-shadow: 0 0 0 2px #1a1a1a, 0 2px 6px rgba(0,0,0,.4);
    }
  `]
})
export class MapaUbicacionComponent implements AfterViewInit, OnChanges, OnDestroy {
  @Input() ubicacion: UbicacionDespacho | null | undefined = null;
  @Input() destino = '';
  @ViewChild('mapa') contenedor?: ElementRef<HTMLDivElement>;

  private mapa?: L.Map;
  private marcador?: L.Marker;
  private circulo?: L.Circle;

  get hace(): string {
    if (!this.ubicacion?.registradaEn) return '—';
    const min = Math.max(0, Math.round((Date.now() - new Date(this.ubicacion.registradaEn).getTime()) / 60000));
    if (min < 1) return 'hace un momento';
    if (min < 60) return `hace ${min} min`;
    const h = Math.floor(min / 60);
    return h < 24 ? `hace ${h} h ${min % 60} min` : `hace ${Math.floor(h / 24)} d`;
  }

  ngAfterViewInit(): void { this.dibujar(); }
  // El contenedor aparece/desaparece con @if: se espera a que Angular lo pinte.
  ngOnChanges(): void { setTimeout(() => this.dibujar()); }
  ngOnDestroy(): void { this.destruir(); }

  private dibujar(): void {
    const el = this.contenedor?.nativeElement;
    if (!this.ubicacion || !el) { this.destruir(); return; }
    const punto: L.LatLngTuple = [Number(this.ubicacion.lat), Number(this.ubicacion.lng)];
    if (!this.mapa || this.mapa.getContainer() !== el) {
      this.destruir();
      this.mapa = L.map(el, { scrollWheelZoom: false }).setView(punto, 15);
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19, attribution: '&copy; colaboradores de OpenStreetMap'
      }).addTo(this.mapa);
      const icono = L.divIcon({ className: 'marcador-pedido', html: '<span></span>', iconSize: [18, 18], iconAnchor: [9, 9] });
      this.marcador = L.marker(punto, { icon: icono, keyboard: false }).addTo(this.mapa);
      this.circulo = L.circle(punto, { radius: this.ubicacion.precision || 0, color: '#D4A935', weight: 1, fillOpacity: .12 }).addTo(this.mapa);
    } else {
      this.marcador?.setLatLng(punto);
      this.circulo?.setLatLng(punto).setRadius(this.ubicacion.precision || 0);
      this.mapa.setView(punto, this.mapa.getZoom());
    }
    this.marcador?.bindTooltip('Pedido rumbo a ' + this.destino);
  }

  private destruir(): void {
    this.mapa?.remove();
    this.mapa = undefined; this.marcador = undefined; this.circulo = undefined;
  }
}
