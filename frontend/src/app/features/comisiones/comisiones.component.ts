import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { ComisionesService, ComisionesData, ComisionFila, DistribucionItem, AreaComision, AREAS_COMISION, Kpi } from '../../core/services/comisiones.service';
import { CabecerasService, ComisionTrabajador } from '../../core/services/cabeceras.service';

@Component({
    selector: 'app-comisiones',
    templateUrl: './comisiones.component.html',
    styleUrls: ['./comisiones.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class ComisionesComponent implements OnInit {

  private comisionesService = inject(ComisionesService);
  private cabecerasService = inject(CabecerasService);

  /** Pestaña Cabeceras: pago por trabajador según cabeceras aprobadas en el mes. */
  vistaCabeceras = false;
  trabajadores: ComisionTrabajador[] = [];
  detalleAbierto: string | null = null;
  pagoTrabajador: ComisionTrabajador | null = null;

  seleccionarCabeceras(): void {
    if (this.vistaCabeceras || this.accionEnCurso) return;
    this.vistaCabeceras = true; this.pago = null; this.mensaje = '';
    this.cargarComisiones();
  }

  private cargarCabeceras(solicitud: number): void {
    this.cabecerasService.comisiones(this.periodo).subscribe({
      next: d => { if (solicitud !== this.solicitudCarga) return; this.kpis = d.kpis; this.trabajadores = d.filas; this.cargando = false; },
      error: () => { if (solicitud !== this.solicitudCarga) return; this.errorCarga = 'No se pudieron cargar las comisiones de cabeceras.'; this.cargando = false; }
    });
  }

  abrirPagoTrabajador(t: ComisionTrabajador): void { this.pagoTrabajador = t; this.referencia = ''; this.errorCarga = ''; }
  registrarPagoTrabajador(): void {
    const t = this.pagoTrabajador;
    if (!t || !this.referencia.trim() || this.accionEnCurso) return;
    const ids = t.detalle.filter(d => d.estado === 'aprobado').map(d => d.id);
    if (!ids.length) return;
    this.accionEnCurso = true;
    this.cabecerasService.pagar(ids, this.referencia.trim()).subscribe({
      next: () => { this.accionEnCurso = false; this.pagoTrabajador = null; this.mensaje = 'Pago a ' + t.trabajador + ' registrado.'; this.cargarComisiones(); },
      error: e => { this.accionEnCurso = false; this.errorCarga = e?.error?.mensaje || 'No se pudo registrar el pago.'; }
    });
  }

  readonly areas = AREAS_COMISION;
  areaActiva: AreaComision = 'tapiceria';
  subareaActiva = 'tapiceria-1';
  private solicitudCarga = 0;

  get nombreArea(): string { return this.areas.find(a => a.id === this.areaActiva)!.nombre; }

  get subareas() { return this.areas.find(a => a.id === this.areaActiva)!.subareas; }
  get nombreSeleccion(): string { return this.subareas.find(s => s.id === this.subareaActiva)!.nombre; }

  seleccionarSubarea(subarea: string): void {
    if (this.subareaActiva === subarea || this.accionEnCurso || !this.subareas.some(s => s.id === subarea)) return;
    this.subareaActiva = subarea; this.pago = null; this.mensaje = '';
    this.cargarComisiones();
  }

  seleccionarArea(area: AreaComision): void {
    if ((this.areaActiva === area && !this.vistaCabeceras) || this.accionEnCurso) return;
    this.vistaCabeceras = false;
    this.areaActiva = area; this.subareaActiva = this.subareas[0].id; this.pago = null; this.mensaje = '';
    this.cargarComisiones();
  }

  periodo = [new Date().getFullYear(), String(new Date().getMonth() + 1).padStart(2, '0')].join('-');
  accionEnCurso = false; pago: ComisionFila | null = null; referencia = ''; mensaje = '';
  kpis: Kpi[] = [];
  filas: ComisionFila[] = [];
  barrasModelo: DistribucionItem[] = [];
  barrasRelleno: DistribucionItem[] = [];
  cargando = false;
  errorCarga = '';

  ngOnInit(): void {
    this.cargarComisiones();
  }

  cargarComisiones(): void {
    const solicitud = ++this.solicitudCarga;
    this.errorCarga = '';
    this.kpis = []; this.filas = []; this.barrasModelo = []; this.barrasRelleno = []; this.trabajadores = [];
    this.cargando = true;
    if (this.vistaCabeceras) { this.cargarCabeceras(solicitud); return; }
    this.comisionesService.getComisiones(this.periodo, this.areaActiva, this.subareaActiva).subscribe({
      next: (data) => {
        if (solicitud === this.solicitudCarga) this.aplicarDatos(data);
      },
      error: () => {
        if (solicitud !== this.solicitudCarga) return;
        this.errorCarga = 'No se pudieron cargar los datos. Comprueba la conexión y tus permisos.';
        this.kpis = []; this.filas = []; this.barrasModelo = []; this.barrasRelleno = [];
        this.cargando = false;
      }
    });
  }

  private aplicarDatos(data: ComisionesData): void {
    this.kpis = data.kpis;
    this.filas = data.filas;
    this.barrasModelo = data.distribucionModelo;
    this.barrasRelleno = data.distribucionRelleno;
    this.cargando = false;
  }

  get totalMonto(): number {
    return this.filas.reduce((sum, f) => sum + f.monto, 0);
  }

  get totalModelo(): number {
    return this.barrasModelo.reduce((sum, b) => sum + b.valor, 0);
  }

  get totalRelleno(): number {
    return this.barrasRelleno.reduce((sum, b) => sum + b.valor, 0);
  }

  get claseEstado(): Record<string, string> {
    return {
      'Estimado': 'pill-slate',
      'Sin tarifa': 'pill-warning',
      'Pendiente': 'pill-warning',
      'Pagado': 'pill-success'
    };
  }

  montoTexto(valor: number): string {
    return this.comisionesService.montoTexto(valor);
  }

  exportarReporte(): void {
    if (this.vistaCabeceras) {
      this.cabecerasService.exportar(this.periodo).subscribe({
        next: blob => this.descargar(blob, 'Reporte_Cabeceras_' + this.periodo + '_LatinDream.xlsx'),
        error: () => { this.errorCarga = 'No se pudo exportar el reporte.'; }
      });
      return;
    }
    const area = this.areaActiva;
    const subarea = this.subareaActiva;
    this.comisionesService.exportarReporteExcel(this.periodo, area, subarea).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'Reporte_Comisiones_' + subarea + '_LatinDream.xlsx';
        a.click();
        window.URL.revokeObjectURL(url);
      },
      error: () => { this.errorCarga = 'No se pudo exportar el reporte.'; }
    });
  }

  liquidar(f: ComisionFila): void {
    if (this.accionEnCurso || !f.puedeLiquidar || !confirm('¿Liquidar la comisión de ' + this.nombreSeleccion + ' de ' + f.tipo + ' por ' + this.montoTexto(f.monto) + '? El importe quedará fijado.')) return;
    this.accionEnCurso = true; this.errorCarga = ''; this.mensaje = '';
    this.comisionesService.liquidar(f.ordenId, f.area, f.subarea).subscribe({ next: () => { this.accionEnCurso = false; this.mensaje = 'Liquidación registrada.'; this.cargarComisiones(); }, error: e => { this.accionEnCurso = false; this.errorCarga = e?.error?.mensaje || 'No se pudo liquidar.'; } });
  }
  abrirPago(f: ComisionFila): void { this.pago = f; this.referencia = ''; this.errorCarga = ''; }
  registrarPago(): void {
    if (!this.pago?.liquidacionId || !this.referencia.trim() || this.accionEnCurso) return;
    this.accionEnCurso = true;
    this.comisionesService.pagar(this.pago.liquidacionId, this.referencia).subscribe({ next: () => { this.accionEnCurso = false; this.pago = null; this.mensaje = 'Pago registrado.'; this.cargarComisiones(); }, error: e => { this.accionEnCurso = false; this.errorCarga = e?.error?.mensaje || 'No se pudo registrar el pago.'; } });
  }
  private descargar(blob: Blob, nombre: string): void {
    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url; a.download = nombre; a.click();
    window.URL.revokeObjectURL(url);
  }
  porcentajeBarra(valor: number, total: number): number {
    if (!total) return 0;
    return Math.round((valor / total) * 100);
  }
}
