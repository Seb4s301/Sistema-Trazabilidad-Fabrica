import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ENDPOINTS } from '../api.config';

export type AreaComision = 'tapiceria' | 'carpinteria' | 'cabeceras';
export interface SubareaComision { id: string; nombre: string; }
export const AREAS_COMISION: { id: AreaComision; nombre: string; subareas: SubareaComision[] }[] = [
  { id: 'tapiceria', nombre: 'Tapicería', subareas: [
    { id: 'tapiceria-1', nombre: 'Tapicería 1' }, { id: 'tapiceria-2', nombre: 'Tapicería 2' }, { id: 'tapiceria-3', nombre: 'Tapicería 3' }
  ] },
  { id: 'carpinteria', nombre: 'Carpintería', subareas: [
    { id: 'carpinteria-tarimas-1', nombre: 'Carpintería - Tarimas 1' }, { id: 'carpinteria-tarimas-2', nombre: 'Carpintería - Tarimas 2' },
    { id: 'carpinteria-cabeceras-1', nombre: 'Carpintería - Cabeceras 1' }, { id: 'carpinteria-cabeceras-2', nombre: 'Carpintería - Cabeceras 2' }
  ] },
  { id: 'cabeceras', nombre: 'Cabeceras', subareas: [{ id: 'cabeceras', nombre: 'Cabeceras' }] }
];

export interface ComisionFila {
  area: AreaComision;
  subarea: string;
  tipo: string;
  modelo: string;
  categoria: string;
  unidades: number;
  precioBase: number;
  porcentaje: number;
  monto: number;
  estado: 'Estimado' | 'Sin tarifa' | 'Pendiente' | 'Pagado';
  ordenId: string; liquidacionId?: string; puedeLiquidar: boolean; referenciaPago?: string; liquidadoEn?: string; pagadoEn?: string;
}

export interface Kpi {
  etiqueta: string;
  valor: string;
  nota?: string;
  notaTipo?: string;
}

export interface DistribucionItem {
  label: string;
  valor: number;
}

export interface ComisionesData {
  kpis: Kpi[];
  filas: ComisionFila[];
  distribucionModelo: DistribucionItem[];
  distribucionRelleno: DistribucionItem[];
  maxModelo: number;
  maxRelleno: number;
}

@Injectable({ providedIn: 'root' })
export class ComisionesService {

  constructor(private http: HttpClient) {}

  getComisiones(periodo?: string, area: AreaComision = 'tapiceria', subarea?: string): Observable<ComisionesData> {
    return this.http.get<ComisionesData>(`${ENDPOINTS.comisiones}`, { params: { area, ...(periodo ? { periodo } : {}), ...(subarea ? { subarea } : {}) } });
  }

  exportarReporteExcel(periodo?: string, area: AreaComision = 'tapiceria', subarea?: string): Observable<Blob> {
    return this.http.get(`${ENDPOINTS.comisiones}/reporte/excel`, { responseType: 'blob', params: { area, ...(periodo ? { periodo } : {}), ...(subarea ? { subarea } : {}) } });
  }

  liquidar(id: string, area: AreaComision, subarea: string): Observable<ComisionFila> { return this.http.post<ComisionFila>(`${ENDPOINTS.comisiones}/ordenes/${id}/liquidar`, {}, { params: { area, subarea } }); }
  pagar(id: string, referencia: string): Observable<unknown> { return this.http.post(`${ENDPOINTS.comisiones}/liquidaciones/${id}/pago`, { referencia }); }
  montoTexto(valor: number): string {
    return '$' + valor.toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
}
