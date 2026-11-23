import { AfterViewInit, Component, ElementRef, EventEmitter, Input, OnDestroy, Output, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { Subscription } from 'rxjs';
import { Despacho, DespachosService } from '../../core/services/despachos.service';

@Component({
  selector: 'app-detalle-despacho-modal',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './detalle-despacho-modal.component.html',
  styleUrls: ['../../shared/modal.scss', './detalle-despacho-modal.component.scss']
})
export class DetalleDespachoModalComponent implements AfterViewInit, OnDestroy {
  private servicio = inject(DespachosService);
  private sanitizer = inject(DomSanitizer);
  @Input({ required: true }) despacho!: Despacho;
  @Input() puedeEditar = false;
  @Input() puedeCambiarEstado = false;
  @Output() cerrado = new EventEmitter<void>();
  @Output() editar = new EventEmitter<Despacho>();
  @Output() cambiarEstado = new EventEmitter<Despacho>();
  @ViewChild('dialogo') dialogo!: ElementRef<HTMLDialogElement>;
  guiaUrl = '';
  guiaVista: SafeResourceUrl | null = null;
  cargandoGuia = false;
  errorGuia = '';
  private peticion?: Subscription;

  ngAfterViewInit(): void {
    this.dialogo.nativeElement.showModal();
  }

  cargarGuia(): void {
    if (this.cargandoGuia || this.guiaUrl) return;
    this.cargandoGuia = true; this.errorGuia = '';
    this.peticion = this.servicio.guiaRemision(this.despacho.codigo).subscribe({
      next: pdf => {
        this.guiaUrl = URL.createObjectURL(new Blob([pdf], { type: 'application/pdf' }));
        this.guiaVista = this.sanitizer.bypassSecurityTrustResourceUrl(this.guiaUrl);
        this.cargandoGuia = false;
      },
      error: () => { this.cargandoGuia = false; this.errorGuia = 'No se pudo abrir la guía de remisión. Vuelve a intentarlo.'; }
    });
  }

  cerrar(): void { this.cerrado.emit(); }

  cerrarDesdeFondo(event: MouseEvent): void {
    if (event.target !== this.dialogo.nativeElement) return;
    const rect = this.dialogo.nativeElement.getBoundingClientRect();
    if (event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom) this.cerrar();
  }

  ngOnDestroy(): void {
    this.peticion?.unsubscribe();
    if (this.guiaUrl) URL.revokeObjectURL(this.guiaUrl);
    this.dialogo.nativeElement.close();
  }
}
