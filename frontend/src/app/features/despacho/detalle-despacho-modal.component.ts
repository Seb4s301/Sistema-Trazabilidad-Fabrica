import { AfterViewInit, Component, ElementRef, EventEmitter, Input, OnDestroy, Output, ViewChild, inject, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Subscription } from 'rxjs';
import { Despacho, DespachosService } from '../../core/services/despachos.service';

@Component({
    selector: 'app-detalle-despacho-modal',
    imports: [CommonModule],
    templateUrl: './detalle-despacho-modal.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    styleUrls: ['../../shared/modal.scss', './detalle-despacho-modal.component.scss']
})
export class DetalleDespachoModalComponent implements AfterViewInit, OnDestroy {
  private servicio = inject(DespachosService);
  @Input({ required: true }) despacho!: Despacho;
  @Input() puedeEditar = false;
  @Input() puedeCambiarEstado = false;
  /** M-01: solo gerencia/despacho pueden descargar la guía (el backend también lo exige). */
  @Input() puedeVerGuia = false;
  @Output() cerrado = new EventEmitter<void>();
  @Output() editar = new EventEmitter<Despacho>();
  @Output() cambiarEstado = new EventEmitter<Despacho>();
  @ViewChild('dialogo') dialogo!: ElementRef<HTMLDialogElement>;
  cargandoGuia = false;
  errorGuia = '';
  private peticion?: Subscription;

  ngAfterViewInit(): void {
    this.dialogo.nativeElement.showModal();
  }

  /**
   * M-07: la guía la subió otro usuario, así que nunca se renderiza dentro de la app
   * (sin iframe ni bypassSecurityTrust*). Se descarga como archivo con un tipo genérico
   * para que el navegador no lo abra en el origen de la aplicación.
   */
  descargarGuia(): void {
    if (this.cargandoGuia) return;
    this.cargandoGuia = true; this.errorGuia = '';
    this.peticion = this.servicio.guiaRemision(this.despacho.codigo).subscribe({
      next: pdf => {
        const url = URL.createObjectURL(new Blob([pdf], { type: 'application/octet-stream' }));
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = this.nombreArchivo();
        enlace.rel = 'noopener';
        enlace.click();
        setTimeout(() => URL.revokeObjectURL(url), 0);
        this.cargandoGuia = false;
      },
      error: () => { this.cargandoGuia = false; this.errorGuia = 'No se pudo descargar la guía de remisión. Vuelve a intentarlo.'; }
    });
  }

  private nombreArchivo(): string {
    const base = (this.despacho.guiaRemisionNombre || `guia-remision-${this.despacho.codigo}`).replace(/[^\w .-]/g, '_');
    return base.toLowerCase().endsWith('.pdf') ? base : `${base}.pdf`;
  }

  cerrar(): void { this.cerrado.emit(); }

  cerrarDesdeFondo(event: MouseEvent): void {
    if (event.target !== this.dialogo.nativeElement) return;
    const rect = this.dialogo.nativeElement.getBoundingClientRect();
    if (event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom) this.cerrar();
  }

  ngOnDestroy(): void {
    this.peticion?.unsubscribe();
    this.dialogo.nativeElement.close();
  }
}
