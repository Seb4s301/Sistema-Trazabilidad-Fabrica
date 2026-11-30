import { ProgramarDespachoComponent } from './programar-despacho.component';
import { DetalleDespachoModalComponent } from './detalle-despacho-modal.component';
import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Routes } from '@angular/router';
import { DespachoComponent } from './despacho.component';
import { EstadoDespachoModalComponent } from './estado-despacho-modal.component';
import { MapaUbicacionComponent } from './mapa-ubicacion.component';

const routes: Routes = [
  { path: '', component: DespachoComponent }
];

@NgModule({
  declarations: [DespachoComponent],
  imports: [DetalleDespachoModalComponent, ProgramarDespachoComponent,CommonModule, FormsModule, RouterModule.forChild(routes), EstadoDespachoModalComponent, MapaUbicacionComponent]
})
export class DespachoModule {}
