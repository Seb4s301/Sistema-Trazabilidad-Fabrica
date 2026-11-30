import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_BASE, ENDPOINTS } from '../api.config';
import { Kpi } from './comisiones.service';

export type EstadoCabecera = 'por_asignar' | 'asignado' | 'en_revision' | 'aprobado' | 'pagado';

export interface FotoCabecera { id: string; subidoEn: string; subidoPor: string; resultado: 'pendiente' | 'aprobado' | 'rechazado'; nota?: string | null; }

export interface TrabajoCabecera {
  id: string; ordenId: string; orden: string; fechaEntrega?: string; prioridad?: string;
  modelo: string; medida: string; material: string; unidades: number; estado: EstadoCabecera;
  trabajadorId?: string | null; trabajador?: string | null; asignadoEn?: string | null; motivoRechazo?: string | null;
  verificadoPor?: string | null; verificadoEn?: string | null; montoUnitario?: number | null; monto?: number | null;
  pagadoEn?: string | null; referenciaPago?: string | null; fotos: FotoCabecera[];
}

export interface TableroCabeceras {
  conteo: Record<EstadoCabecera, number>;
  trabajos: TrabajoCabecera[];
  trabajadores: { id: string; nombre: string }[];
}

export interface ComisionTrabajador {
  trabajadorId: string; trabajador: string; cabeceras: number; unidades: number;
  total: number; pendiente: number; pagado: number; detalle: TrabajoCabecera[];
}

export interface Trabajador { id?: string; nombre: string; area?: string; activo: boolean; }
export interface TarifaCabecera { id?: string; modeloCabecera: string; medida: string; material: string; montoUnitario: number; vigenteDesde: string; vigenteHasta: string | null; }

export const ESTADOS_CABECERA: { id: EstadoCabecera; nombre: string }[] = [
  { id: 'por_asignar', nombre: 'Por asignar' },
  { id: 'asignado', nombre: 'En fabricación' },
  { id: 'en_revision', nombre: 'Por verificar' },
  { id: 'aprobado', nombre: 'Aprobadas' },
  { id: 'pagado', nombre: 'Pagadas' }
];

/** Límite del backend para fotos (JPG/PNG). */
export const MAX_FOTO_BYTES = 5 * 1024 * 1024;

@Injectable({ providedIn: 'root' })
export class CabecerasService {
  constructor(private http: HttpClient) {}

  tablero(): Observable<TableroCabeceras> { return this.http.get<TableroCabeceras>(ENDPOINTS.cabeceras); }
  asignar(id: string, trabajadorId: string): Observable<TrabajoCabecera> {
    return this.http.post<TrabajoCabecera>(`${ENDPOINTS.cabeceras}/${id}/asignar`, { trabajadorId });
  }
  subirFoto(id: string, nombre: string, contenidoBase64: string): Observable<TrabajoCabecera> {
    return this.http.post<TrabajoCabecera>(`${ENDPOINTS.cabeceras}/${id}/evidencias`, { nombre, contenidoBase64 });
  }
  /** La foto requiere el token, por eso se descarga como blob y no con un <img src> directo. */
  foto(id: string): Observable<Blob> { return this.http.get(`${ENDPOINTS.cabeceras}/evidencias/${id}`, { responseType: 'blob' }); }
  verificar(id: string, resultado: 'aprobado' | 'rechazado', nota: string): Observable<TrabajoCabecera> {
    return this.http.post<TrabajoCabecera>(`${ENDPOINTS.cabeceras}/${id}/verificar`, { resultado, nota });
  }
  pagar(trabajoIds: string[], referencia: string): Observable<{ pagados: number; total: number }> {
    return this.http.post<{ pagados: number; total: number }>(`${ENDPOINTS.cabeceras}/pagos`, { trabajoIds, referencia });
  }

  comisiones(periodo: string): Observable<{ kpis: Kpi[]; filas: ComisionTrabajador[] }> {
    return this.http.get<{ kpis: Kpi[]; filas: ComisionTrabajador[] }>(`${ENDPOINTS.comisiones}/cabeceras`, { params: { periodo } });
  }
  exportar(periodo: string): Observable<Blob> {
    return this.http.get(`${ENDPOINTS.comisiones}/cabeceras/reporte/excel`, { responseType: 'blob', params: { periodo } });
  }

  catalogo(): Observable<{ trabajadores: Trabajador[]; tarifas: TarifaCabecera[] }> {
    return this.http.get<{ trabajadores: Trabajador[]; tarifas: TarifaCabecera[] }>(`${API_BASE}/administracion/cabeceras`);
  }
  guardarTrabajador(t: Trabajador): Observable<Trabajador> {
    const cuerpo = { nombre: t.nombre, activo: t.activo };
    return t.id ? this.http.put<Trabajador>(`${API_BASE}/administracion/trabajadores/${t.id}`, cuerpo)
      : this.http.post<Trabajador>(`${API_BASE}/administracion/trabajadores`, cuerpo);
  }
  guardarTarifa(t: TarifaCabecera): Observable<TarifaCabecera> {
    return t.id ? this.http.put<TarifaCabecera>(`${API_BASE}/administracion/tarifas-cabecera/${t.id}`, t)
      : this.http.post<TarifaCabecera>(`${API_BASE}/administracion/tarifas-cabecera`, t);
  }
}
