import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdministracionService, ModeloGestion, TarifaGestion } from '../../core/services/administracion.service';
import { AREAS_COMISION } from '../../core/services/comisiones.service';
import { CabecerasService, TarifaCabecera, Trabajador } from '../../core/services/cabeceras.service';
@Component({
    imports: [CommonModule, FormsModule], changeDetection: ChangeDetectionStrategy.Eager,
 templateUrl: './administracion.component.html'
})
export class AdministracionComponent implements OnInit {
 private servicio=inject(AdministracionService);
 private cabeceras=inject(CabecerasService);
 readonly medidas=['1.5 Plazas','2 Plazas','Queen','King'];
 trabajadores: Trabajador[]=[]; tarifasCabecera: TarifaCabecera[]=[];
 trabajador=this.nuevoTrabajador(); tarifaCabecera=this.nuevaTarifaCabecera();
 nuevoTrabajador(): Trabajador { return { nombre:'', activo:true }; }
 nuevaTarifaCabecera(): TarifaCabecera { return { modeloCabecera:'', medida:'Queen', material:'', montoUnitario:0, vigenteDesde:'', vigenteHasta:null }; }
 cargarCabeceras(): void { this.cabeceras.catalogo().subscribe({ next:d=>{this.trabajadores=d.trabajadores;this.tarifasCabecera=d.tarifas;}, error:()=>{this.error='No se pudo cargar el catálogo de cabeceras.';} }); }
 editarTrabajador(t: Trabajador): void { this.trabajador={...t}; this.error=''; this.mensaje=''; }
 editarTarifaCabecera(t: TarifaCabecera): void { this.tarifaCabecera={...t}; this.error=''; this.mensaje=''; }
 guardarTrabajador(): void {
  if(this.guardando)return; this.guardando=true;this.error='';this.mensaje='';
  this.cabeceras.guardarTrabajador(this.trabajador).subscribe({next:()=>{this.guardando=false;this.trabajador=this.nuevoTrabajador();this.mensaje='Trabajador guardado.';this.cargarCabeceras();},error:e=>{this.guardando=false;this.error=e?.error?.mensaje||'No se pudo guardar el trabajador.';}});
 }
 guardarTarifaCabecera(): void {
  if(this.guardando)return; this.guardando=true;this.error='';this.mensaje='';
  this.cabeceras.guardarTarifa({...this.tarifaCabecera,vigenteHasta:this.tarifaCabecera.vigenteHasta||null}).subscribe({next:()=>{this.guardando=false;this.tarifaCabecera=this.nuevaTarifaCabecera();this.mensaje='Tarifa de cabecera guardada.';this.cargarCabeceras();},error:e=>{this.guardando=false;this.error=e?.error?.mensaje||'No se pudo guardar la tarifa de cabecera.';}});
 }
 readonly areas = AREAS_COMISION;
 modelos: ModeloGestion[]=[]; tarifas: TarifaGestion[]=[];
 modelo=this.nuevoModelo(); tarifa=this.nuevaTarifa(); error=''; mensaje=''; cargando=false; guardando=false;
 get subareasTarifa() { return this.areas.find(a => a.id === this.tarifa.area)!.subareas; }
 cambiarAreaTarifa(): void { this.tarifa.subarea = this.subareasTarifa[0].id; }
 nombreSubarea(id: string): string { return this.areas.flatMap(a => a.subareas).find(s => s.id === id)?.nombre || id; }
 ngOnInit(): void { this.cargar(); this.cargarCabeceras(); }
 nuevoModelo(): ModeloGestion { return { codigo:'',nombre:'',categoria:'',dimensiones:'',relleno:'',activo:true }; }
 nuevaTarifa(): TarifaGestion { return { area:'tapiceria', subarea:'tapiceria-1', modeloId:'', precioBase:0, porcentaje:0, vigenteDesde:'', vigenteHasta:null }; }
 cargar(): void { this.cargando=true; this.servicio.listar().subscribe({ next:d=>{this.modelos=d.modelos;this.tarifas=d.tarifas;this.cargando=false;},error:()=>{this.error='No se pudo cargar la administración.';this.cargando=false;} }); }
 editarModelo(m: ModeloGestion): void { this.modelo={...m}; this.error=''; this.mensaje=''; }
 editarTarifa(t: TarifaGestion): void { this.tarifa={...t}; this.error=''; this.mensaje=''; }
 guardarModelo(): void {
  if(this.guardando)return; this.guardando=true;this.error='';this.mensaje='';
  this.servicio.guardarModelo(this.modelo).subscribe({next:()=>{this.guardando=false;this.modelo=this.nuevoModelo();this.mensaje='Modelo guardado.';this.cargar();},error:e=>{this.guardando=false;this.error=e?.error?.mensaje||'No se pudo guardar el modelo.';}});
 }
 guardarTarifa(): void {
  if(this.guardando)return;this.guardando=true;this.error='';this.mensaje='';
  this.servicio.guardarTarifa({...this.tarifa,vigenteHasta:this.tarifa.vigenteHasta||null}).subscribe({next:()=>{this.guardando=false;this.tarifa=this.nuevaTarifa();this.mensaje='Tarifa guardada.';this.cargar();},error:e=>{this.guardando=false;this.error=e?.error?.mensaje||'No se pudo guardar la tarifa.';}});
 }
}
