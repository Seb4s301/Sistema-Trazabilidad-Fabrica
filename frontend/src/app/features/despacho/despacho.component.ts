import { AuthService } from '../../core/auth.service';
import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { DespachosService, DespachosData, Despacho } from '../../core/services/despachos.service';

@Component({
    selector: 'app-despacho',
    templateUrl: './despacho.component.html',
    styleUrls: ['./despacho.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class DespachoComponent implements OnInit {

  public authService = inject(AuthService);

  private despachosService = inject(DespachosService);

  programarVisible = false;
  editando: Despacho | null = null;

  tituloFecha = '';
  resumen = '';
  detalleAbierto: Despacho | null = null;
  rutaAbierta: string | null = null;
  /** Código del despacho cuya ubicación se está obteniendo/enviando. */
  compartiendo: string | null = null;
  mensajeUbicacion = '';
  errorUbicacion = '';
  modalEstadoVisible = false;
  despachoSeleccionado: Despacho | null = null;

  filtroEstado = '';
  filtroCliente = '';
  filtroVehiculo = '';
  filtroFecha = '';

  kpis: DespachosData['kpis'] = [];
  despachos: Despacho[] = [];
  historial: DespachosData['historial'] = [];
  banner = '';
  cargando = false;
  errorCarga = '';

  ngOnInit(): void {
    this.cargarDespachos();
  }

  cargarDespachos(): void {
    this.errorCarga = '';
    this.cargando = true;
    this.despachosService.getDespachos().subscribe({
      next: (data) => {
        this.tituloFecha = data.tituloFecha;
        this.resumen = data.resumen;
        this.banner = data.banner;
        this.kpis = data.kpis;
        this.despachos = data.despachos;
        if (this.detalleAbierto) this.detalleAbierto = data.despachos.find(d => d.codigo === this.detalleAbierto?.codigo) || null;
        this.historial = data.historial;
        this.cargando = false;
      },
      error: () => {
        this.errorCarga = 'No se pudieron cargar los datos. Comprueba la conexión y tus permisos.';
        this.kpis = []; this.despachos = []; this.historial = [];
        this.cargando = false;
      }
    });
  }

  get despachosFiltrados(): Despacho[] {
    return this.despachos.filter(d =>
      (!this.filtroEstado || d.estado === this.filtroEstado) &&
      (!this.filtroCliente || d.cliente === this.filtroCliente) &&
      (!this.filtroVehiculo || d.vehiculo === this.filtroVehiculo) &&
      (!this.filtroFecha || d.fecha_salida === this.filtroFecha)
    );
  }

  get clientes(): string[] {
    return Array.from(new Set(this.despachos.map(d => d.cliente)));
  }

  get vehiculos(): string[] {
    return Array.from(new Set(this.despachos.map(d => d.vehiculo)));
  }

  estadoLabel(e: string): string {
    if (e === 'programado') return 'Programado';
    if (e === 'transito') return 'En tránsito';
    if (e === 'cancelado') return 'Cancelado';
    return e === 'entregado' ? 'Entregado' : e;
  }

  claseEstado(e: string): string {
    if (e === 'programado') return 'pill-warning';
    if (e === 'transito') return 'pill-slate';
    return e === 'cancelado' ? 'pill-danger' : 'pill-success';
  }

  claseHistorial(estado: string): string {
    if (estado === 'Entregado') return 'pill-success';
    if (estado === 'Cancelado') return 'pill-danger';
    return 'pill-warning';
  }

  programar(d: Despacho | null = null): void { this.editando = d; this.programarVisible = true; }
  onGuardado(): void { this.programarVisible = false; this.editando = null; this.cargarDespachos(); }
  puedeEditar(d: Despacho): boolean { return this.authService.puedeGestionarDespacho() && (d.estado === 'programado' || (d.estado === 'transito' && !d.lotes.length)); }
  abrirDetalle(d: Despacho): void {
    this.detalleAbierto = d;
  }

  /** El conductor envía su posición actual; el mapa muestra el último punto compartido. */
  compartirUbicacion(d: Despacho): void {
    if (this.compartiendo) return;
    this.mensajeUbicacion = ''; this.errorUbicacion = '';
    const geo = typeof navigator !== 'undefined' ? navigator.geolocation : undefined;
    if (!geo) { this.errorUbicacion = 'Este navegador no permite obtener la ubicación.'; return; }
    this.compartiendo = d.codigo;
    const enviar = (pos: GeolocationPosition) => {
      const punto = { lat: pos.coords.latitude, lng: pos.coords.longitude, precision: pos.coords.accuracy != null ? Math.round(pos.coords.accuracy) : null };
      this.despachosService.compartirUbicacion(d.codigo, punto).subscribe({
        next: u => { d.ubicacion = u; this.compartiendo = null; this.mensajeUbicacion = 'Ubicación compartida.'; },
        error: e => { this.compartiendo = null; this.errorUbicacion = e?.error?.mensaje || 'No se pudo guardar la ubicación.'; }
      });
    };
    const fallar = (err: GeolocationPositionError | null) => {
      this.compartiendo = null;
      this.errorUbicacion = err?.code === 1 ? 'Permite el acceso a la ubicación en el navegador para compartirla.'
        : err?.code === 3 ? 'No se obtuvo la ubicación a tiempo. Revisa que la ubicación del dispositivo esté activada e inténtalo de nuevo.'
        : 'El dispositivo no pudo determinar su ubicación. Revisa que la ubicación del sistema esté activada.';
    };
    // Primero se pide el GPS; los equipos sin GPS (PC, algunos móviles en interiores) suelen agotar el tiempo
    // con alta precisión, así que se reintenta con la ubicación por red (Wi-Fi/IP), más rápida aunque menos exacta.
    geo.getCurrentPosition(enviar, err => {
      if (err?.code === 1) { fallar(err); return; }
      geo.getCurrentPosition(enviar, fallar, { enableHighAccuracy: false, timeout: 20000, maximumAge: 300000 });
    }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 30000 });
  }

  visualizarRuta(d: Despacho): void {
    this.mensajeUbicacion = ''; this.errorUbicacion = '';
    this.rutaAbierta = this.rutaAbierta === d.codigo ? null : d.codigo;
  }

  abrirModalEstado(d: Despacho): void {
    this.despachoSeleccionado = d;
    this.modalEstadoVisible = true;
  }

  cerrarModalEstado(): void {
    this.modalEstadoVisible = false;
    this.despachoSeleccionado = null;
  }

  onEstadoCambiado(): void {
    this.cerrarModalEstado();
    this.cargarDespachos(); // Recargar datos
  }


}
