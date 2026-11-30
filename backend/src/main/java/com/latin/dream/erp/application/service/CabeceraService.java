package com.latin.dream.erp.application.service;

import com.latin.dream.erp.application.dto.CabeceraDtos;
import com.latin.dream.erp.crosscutting.exception.BusinessException;
import com.latin.dream.erp.domain.entity.*;
import com.latin.dream.erp.domain.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.latin.dream.erp.domain.entity.TrabajoCabecera.*;

/**
 * Flujo de cabeceras: la encargada asigna cada cabecera a un trabajador, sube la foto que él envía,
 * supervisora/gerente comprueba medida y material, y al aprobar se congela el monto a pagar al trabajador.
 */
@Service @Transactional
public class CabeceraService {
    private static final int MAX_FOTO = 5 * 1024 * 1024;

    private final TrabajoCabeceraRepository trabajos;
    private final EvidenciaCabeceraRepository evidencias;
    private final TrabajadorRepository trabajadores;
    private final TarifaCabeceraRepository tarifas;
    private final HistorialService historial;

    public CabeceraService(TrabajoCabeceraRepository trabajos, EvidenciaCabeceraRepository evidencias,
                           TrabajadorRepository trabajadores, TarifaCabeceraRepository tarifas, HistorialService historial) {
        this.trabajos=trabajos; this.evidencias=evidencias; this.trabajadores=trabajadores; this.tarifas=tarifas; this.historial=historial;
    }

    // ------------------------------------------------------------------ órdenes

    /** Crea, actualiza o quita la cabecera de una orden en borrador. */
    public void sincronizarConOrden(Orden orden, CabeceraDtos.CabeceraOrden cabecera) {
        Optional<TrabajoCabecera> previo = trabajos.findByOrdenId(orden.getId());
        if (cabecera == null) {
            previo.ifPresent(t -> {
                if (!POR_ASIGNAR.equals(t.getEstado())) throw error("CABECERA_EN_CURSO","La cabecera ya fue asignada y no se puede quitar");
                trabajos.delete(t);
            });
            return;
        }
        TrabajoCabecera t = previo.orElseGet(() -> TrabajoCabecera.builder().orden(orden).build());
        if (!POR_ASIGNAR.equals(t.getEstado())) throw error("CABECERA_EN_CURSO","La cabecera ya fue asignada y no se puede modificar");
        String medida = cabecera.medida()!=null && !cabecera.medida().isBlank() ? cabecera.medida()
            : orden.getModelo()!=null ? orden.getModelo().getCategoria() : null;
        if (medida == null) throw error("MEDIDA_CABECERA_REQUERIDA","Indica la medida de la cabecera");
        t.setModeloCabecera(cabecera.modelo().trim());
        t.setMedida(medida);
        t.setMaterial(cabecera.material().trim());
        t.setUnidades(orden.getCantidad()==null || orden.getCantidad()<1 ? 1 : orden.getCantidad());
        trabajos.save(t);
    }

    /** Al confirmar la orden las unidades de la cabecera quedan iguales a las de la orden. */
    public void confirmarConOrden(Orden orden) {
        trabajos.findByOrdenId(orden.getId()).ifPresent(t -> { t.setUnidades(orden.getCantidad()); trabajos.save(t); });
    }

    public void eliminarDeBorrador(String ordenId) {
        trabajos.findByOrdenId(ordenId).ifPresent(trabajos::delete);
    }

    @Transactional(readOnly=true)
    public Map<String,Object> resumenDeOrden(String ordenId) {
        return trabajos.findByOrdenId(ordenId).map(this::resumen).orElse(null);
    }

    @Transactional(readOnly=true)
    public Map<String,Map<String,Object>> resumenPorOrden() {
        Map<String,Map<String,Object>> mapa = new HashMap<>();
        trabajos.findAllByOrderByCreadoEnDesc().forEach(t -> mapa.put(t.getOrden().getId(), resumen(t)));
        return mapa;
    }

    private Map<String,Object> resumen(TrabajoCabecera t) {
        Map<String,Object> d=new LinkedHashMap<>();
        d.put("modelo",t.getModeloCabecera()); d.put("medida",t.getMedida()); d.put("material",t.getMaterial());
        d.put("estado",t.getEstado()); d.put("trabajador",t.getTrabajador()==null?null:t.getTrabajador().getNombre());
        return d;
    }

    // ------------------------------------------------------------------ tablero

    @Transactional(readOnly=true)
    public Map<String,Object> listar(String estado) {
        if (estado!=null && !estado.isBlank() && !ESTADOS.contains(estado)) throw error("ESTADO_CABECERA_INVALIDO","Estado de cabecera inválido");
        List<TrabajoCabecera> lista = trabajos.findAllByOrderByCreadoEnDesc().stream()
            .filter(t -> !Set.of("borrador","cancelado").contains(t.getOrden().getEstado()))
            .toList();
        Map<String,Long> conteo = new LinkedHashMap<>();
        ESTADOS.forEach(e -> conteo.put(e, lista.stream().filter(t -> e.equals(t.getEstado())).count()));
        List<TrabajoCabecera> filtrados = estado==null || estado.isBlank() ? lista : lista.stream().filter(t -> estado.equals(t.getEstado())).toList();
        Map<String,List<EvidenciaCabeceraRepository.Resumen>> fotos = filtrados.isEmpty() ? Map.of()
            : evidencias.resumenPorTrabajos(filtrados.stream().map(TrabajoCabecera::getId).toList()).stream()
                .collect(Collectors.groupingBy(EvidenciaCabeceraRepository.Resumen::getTrabajoId, LinkedHashMap::new, Collectors.toList()));
        List<Map<String,Object>> filas = filtrados.stream().map(t -> dto(t, fotos.getOrDefault(t.getId(), List.of()))).toList();
        List<Map<String,Object>> activos = trabajadores.findAllByOrderByNombreAsc().stream().filter(Trabajador::getActivo)
            .map(w -> Map.<String,Object>of("id",w.getId(),"nombre",w.getNombre())).toList();
        return Map.of("conteo",conteo,"trabajos",filas,"trabajadores",activos);
    }

    public Map<String,Object> asignar(String id, String trabajadorId, Usuario usuario) {
        TrabajoCabecera t = bloquear(id);
        exigirOrdenAbierta(t);
        if (!Set.of(POR_ASIGNAR,ASIGNADO).contains(t.getEstado()))
            throw error("CABECERA_NO_ASIGNABLE","Solo se puede asignar una cabecera pendiente o reasignar una que aún no envió foto");
        Trabajador w = trabajadores.findById(trabajadorId).orElseThrow(() -> error("TRABAJADOR_NO_ENCONTRADO","El trabajador no existe"));
        if (!Boolean.TRUE.equals(w.getActivo())) throw error("TRABAJADOR_INACTIVO","El trabajador está inactivo");
        boolean reasigna = t.getTrabajador()!=null;
        t.setTrabajador(w); t.setEstado(ASIGNADO); t.setAsignadoPor(usuario); t.setAsignadoEn(LocalDateTime.now());
        trabajos.save(t);
        registrar(t, usuario, (reasigna ? "Cabecera reasignada a " : "Cabecera asignada a ") + w.getNombre());
        return dto(t, List.of());
    }

    public Map<String,Object> subirEvidencia(String id, CabeceraDtos.Evidencia foto, Usuario usuario) {
        TrabajoCabecera t = bloquear(id);
        exigirOrdenAbierta(t);
        if (!ASIGNADO.equals(t.getEstado())) throw error("CABECERA_SIN_ASIGNAR","Solo se sube la foto de una cabecera asignada y pendiente de revisión");
        byte[] contenido = decodificar(foto);
        EvidenciaCabecera e = new EvidenciaCabecera();
        e.setTrabajo(t); e.setContenido(contenido); e.setTipo(tipoImagen(contenido)); e.setSubidoPor(usuario); e.setSubidoEn(LocalDateTime.now());
        evidencias.save(e);
        t.setEstado(EN_REVISION); t.setMotivoRechazo(null);
        trabajos.save(t);
        registrar(t, usuario, "Foto de cabecera enviada a revisión (" + t.getTrabajador().getNombre() + ")");
        return dto(t, List.of());
    }

    @Transactional(readOnly=true)
    public EvidenciaCabecera obtenerEvidencia(String id) {
        return evidencias.findById(id).orElseThrow(() -> error("EVIDENCIA_NO_ENCONTRADA","La foto no existe"));
    }

    public Map<String,Object> verificar(String id, CabeceraDtos.Verificacion v, Usuario usuario) {
        TrabajoCabecera t = bloquear(id);
        if (!EN_REVISION.equals(t.getEstado())) throw error("CABECERA_NO_EN_REVISION","La cabecera no tiene una foto pendiente de revisión");
        EvidenciaCabecera foto = evidencias.findFirstByTrabajoIdAndResultadoOrderBySubidoEnDesc(t.getId(), EvidenciaCabecera.PENDIENTE)
            .orElseThrow(() -> error("EVIDENCIA_NO_ENCONTRADA","La cabecera no tiene una foto pendiente"));
        String nota = v.nota()==null || v.nota().isBlank() ? null : v.nota().trim();
        LocalDateTime ahora = LocalDateTime.now();
        if ("rechazado".equals(v.resultado())) {
            if (nota == null) throw error("MOTIVO_RECHAZO_REQUERIDO","Indica qué está mal (medida, material u otro)");
            foto.setResultado(EvidenciaCabecera.RECHAZADO); foto.setNota(nota);
            t.setEstado(ASIGNADO); t.setMotivoRechazo(nota);
            registrar(t, usuario, "Foto de cabecera rechazada: " + nota);
        } else {
            TarifaCabecera tarifa = tarifaVigente(t, ahora.toLocalDate());
            foto.setResultado(EvidenciaCabecera.APROBADO); foto.setNota(nota);
            t.setEstado(APROBADO); t.setMotivoRechazo(null);
            t.setMontoUnitario(tarifa.getMontoUnitario());
            t.setMonto(tarifa.getMontoUnitario().multiply(BigDecimal.valueOf(t.getUnidades())));
            registrar(t, usuario, "Cabecera aprobada · " + t.getTrabajador().getNombre() + " · " + dinero(t.getMonto()));
        }
        t.setVerificadoPor(usuario); t.setVerificadoEn(ahora);
        evidencias.save(foto); trabajos.save(t);
        return dto(t, List.of());
    }

    /** Registra el pago de uno o varios trabajos aprobados del mismo trabajador con una sola referencia. */
    public Map<String,Object> pagar(CabeceraDtos.Pago pago, Usuario usuario) {
        String referencia = pago.referencia().trim();
        if (referencia.isEmpty()) throw error("REFERENCIA_REQUERIDA","Indica la referencia del pago (máximo 200 caracteres)");
        List<String> ids = pago.trabajoIds().stream().distinct().sorted().toList();
        List<TrabajoCabecera> seleccion = ids.stream().map(this::bloquear).toList();
        Set<String> personas = seleccion.stream().map(t -> t.getTrabajador()==null ? "" : t.getTrabajador().getId()).collect(Collectors.toSet());
        if (personas.size()!=1) throw error("PAGO_VARIOS_TRABAJADORES","Registra el pago de un trabajador a la vez");
        for (TrabajoCabecera t : seleccion) {
            if (PAGADO.equals(t.getEstado())) {
                if (!referencia.equals(t.getReferenciaPago())) throw error("PAGO_YA_REGISTRADO","Una de las cabeceras ya tiene un pago registrado");
            } else if (!APROBADO.equals(t.getEstado())) throw error("CABECERA_NO_APROBADA","Solo se pagan cabeceras aprobadas");
        }
        LocalDateTime ahora = LocalDateTime.now();
        BigDecimal total = BigDecimal.ZERO;
        int pagados = 0;
        for (TrabajoCabecera t : seleccion) {
            if (PAGADO.equals(t.getEstado())) continue;
            t.setEstado(PAGADO); t.setPagadoEn(ahora); t.setPagadoPor(usuario); t.setReferenciaPago(referencia);
            trabajos.save(t);
            registrar(t, usuario, "Cabecera pagada a " + t.getTrabajador().getNombre() + " · " + referencia);
            total = total.add(t.getMonto()); pagados++;
        }
        return Map.of("pagados",pagados,"total",total,"referencia",referencia);
    }

    // ------------------------------------------------------------------ comisiones por trabajador

    @Transactional(readOnly=true)
    public Map<String,Object> comisiones(YearMonth periodo) {
        List<TrabajoCabecera> lista = trabajos.findByEstadoInAndVerificadoEnGreaterThanEqualAndVerificadoEnLessThan(
            List.of(APROBADO,PAGADO), periodo.atDay(1).atStartOfDay(), periodo.plusMonths(1).atDay(1).atStartOfDay());
        Map<Trabajador,List<TrabajoCabecera>> porTrabajador = lista.stream()
            .collect(Collectors.groupingBy(TrabajoCabecera::getTrabajador, LinkedHashMap::new, Collectors.toList()));
        List<Map<String,Object>> filas = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO, pendiente = BigDecimal.ZERO;
        int unidades = 0;
        for (var entrada : porTrabajador.entrySet()) {
            List<TrabajoCabecera> suyos = entrada.getValue();
            BigDecimal suTotal = suma(suyos), suPendiente = suma(suyos.stream().filter(t -> APROBADO.equals(t.getEstado())).toList());
            int suUnidades = suyos.stream().mapToInt(TrabajoCabecera::getUnidades).sum();
            Map<String,Object> fila = new LinkedHashMap<>();
            fila.put("trabajadorId", entrada.getKey().getId());
            fila.put("trabajador", entrada.getKey().getNombre());
            fila.put("cabeceras", suyos.size());
            fila.put("unidades", suUnidades);
            fila.put("total", suTotal);
            fila.put("pendiente", suPendiente);
            fila.put("pagado", suTotal.subtract(suPendiente));
            fila.put("detalle", suyos.stream().sorted(Comparator.comparing(TrabajoCabecera::getVerificadoEn)).map(t -> dto(t, List.of())).toList());
            filas.add(fila);
            total = total.add(suTotal); pendiente = pendiente.add(suPendiente); unidades += suUnidades;
        }
        filas.sort(Comparator.comparing(f -> (String) f.get("trabajador")));
        String mes = periodo.atDay(1).format(DateTimeFormatter.ofPattern("MMMM uuuu", Locale.forLanguageTag("es-PE")));
        List<Map<String,Object>> kpis = List.of(
            Map.of("etiqueta","Cabeceras aprobadas","valor",String.valueOf(lista.size()),"nota",mes + " · " + unidades + " unidades"),
            Map.of("etiqueta","Total a pagar ($)","valor",dinero(total),"nota",filas.size() + " trabajadores"),
            Map.of("etiqueta","Pendiente de pago ($)","valor",dinero(pendiente),"nota","Aprobadas sin pago registrado","notaTipo","warning"),
            Map.of("etiqueta","Pagado ($)","valor",dinero(total.subtract(pendiente)),"nota",mes));
        return Map.of("kpis",kpis,"filas",filas);
    }

    // ------------------------------------------------------------------ administración

    @Transactional(readOnly=true)
    public Map<String,Object> catalogo() {
        List<Map<String,Object>> personal = trabajadores.findAllByOrderByNombreAsc().stream().map(this::trabajadorDto).toList();
        List<Map<String,Object>> precios = tarifas.findAllByOrderByModeloCabeceraAscMedidaAscMaterialAscVigenteDesdeDesc().stream().map(this::tarifaDto).toList();
        return Map.of("trabajadores",personal,"tarifas",precios);
    }

    /** Modelos y materiales con tarifa vigente, para elegir la cabecera al registrar una orden. */
    @Transactional(readOnly=true)
    public Map<String,Object> opciones() {
        LocalDate hoy = LocalDate.now();
        List<TarifaCabecera> vigentes = tarifas.findAll().stream().filter(t -> t.vigenteEn(hoy)).toList();
        return Map.of("modelos",vigentes.stream().map(TarifaCabecera::getModeloCabecera).distinct().sorted().toList(),
            "materiales",vigentes.stream().map(TarifaCabecera::getMaterial).distinct().sorted().toList());
    }

    public Map<String,Object> trabajador(String id, CabeceraDtos.TrabajadorRequest r) {
        Trabajador w = id==null ? new Trabajador() : trabajadores.findById(id).orElseThrow(() -> error("TRABAJADOR_NO_ENCONTRADO","El trabajador no existe"));
        w.setNombre(r.nombre().trim()); w.setActivo(r.activo());
        return trabajadorDto(trabajadores.saveAndFlush(w));
    }

    public Map<String,Object> tarifa(String id, CabeceraDtos.TarifaCabeceraRequest r) {
        if (r.vigenteHasta()!=null && r.vigenteHasta().isBefore(r.vigenteDesde())) throw error("VIGENCIA_INVALIDA","La vigencia final no puede ser anterior al inicio");
        String modelo = r.modeloCabecera().trim(), material = r.material().trim();
        TarifaCabecera t = id==null ? new TarifaCabecera() : tarifas.findById(id).orElseThrow(() -> error("TARIFA_NO_ENCONTRADA","La tarifa no existe"));
        if (id!=null && (!t.getModeloCabecera().equals(modelo) || !t.getMedida().equals(r.medida()) || !t.getMaterial().equals(material)))
            throw error("TARIFA_COMBINACION_FIJA","No se cambia el modelo, la medida ni el material de una tarifa existente; crea una nueva");
        for (TarifaCabecera otra : tarifas.findByModeloCabeceraAndMedidaAndMaterial(modelo, r.medida(), material)) {
            if (Objects.equals(otra.getId(), id)) continue;
            boolean cruza = (otra.getVigenteHasta()==null || !otra.getVigenteHasta().isBefore(r.vigenteDesde()))
                && (r.vigenteHasta()==null || !r.vigenteHasta().isBefore(otra.getVigenteDesde()));
            if (!cruza) continue;
            // Una tarifa nueva cierra la vigencia abierta anterior de la misma combinación.
            if (id==null && otra.getVigenteHasta()==null && otra.getVigenteDesde().isBefore(r.vigenteDesde())) {
                otra.setVigenteHasta(r.vigenteDesde().minusDays(1)); tarifas.save(otra);
            } else throw error("VIGENCIAS_SOLAPADAS","La tarifa se solapa con otra del mismo modelo, medida y material");
        }
        t.setModeloCabecera(modelo); t.setMedida(r.medida()); t.setMaterial(material); t.setMontoUnitario(r.montoUnitario());
        t.setVigenteDesde(r.vigenteDesde()); t.setVigenteHasta(r.vigenteHasta());
        return tarifaDto(tarifas.saveAndFlush(t));
    }

    // ------------------------------------------------------------------ apoyo

    private TarifaCabecera tarifaVigente(TrabajoCabecera t, LocalDate fecha) {
        return tarifas.findByModeloCabeceraAndMedidaAndMaterial(t.getModeloCabecera(), t.getMedida(), t.getMaterial()).stream()
            .filter(x -> x.vigenteEn(fecha))
            .max(Comparator.comparing(TarifaCabecera::getVigenteDesde))
            .orElseThrow(() -> error("TARIFA_REQUERIDA","No hay tarifa vigente para " + t.getModeloCabecera() + " · " + t.getMedida() + " · " + t.getMaterial()
                + ". Regístrala en Administración antes de aprobar"));
    }

    private byte[] decodificar(CabeceraDtos.Evidencia foto) {
        byte[] contenido;
        try { contenido = Base64.getDecoder().decode(foto.contenidoBase64()); }
        catch (IllegalArgumentException e) { throw error("FOTO_INVALIDA","No se pudo leer la foto"); }
        if (contenido.length > MAX_FOTO || tipoImagen(contenido) == null) throw error("FOTO_INVALIDA","La foto debe ser JPG o PNG de hasta 5 MB");
        return contenido;
    }

    /** Tipo por la firma del archivo, no por la extensión. */
    static String tipoImagen(byte[] b) {
        if (b.length >= 3 && (b[0]&0xFF)==0xFF && (b[1]&0xFF)==0xD8 && (b[2]&0xFF)==0xFF) return "image/jpeg";
        byte[] png = {(byte)0x89,'P','N','G','\r','\n',0x1A,'\n'};
        if (b.length >= png.length && Arrays.equals(Arrays.copyOf(b, png.length), png)) return "image/png";
        return null;
    }

    private TrabajoCabecera bloquear(String id) {
        return trabajos.bloquearPorId(id).orElseThrow(() -> error("CABECERA_NO_ENCONTRADA","La cabecera no existe"));
    }

    private void exigirOrdenAbierta(TrabajoCabecera t) {
        if (Set.of("borrador","cancelado").contains(t.getOrden().getEstado()))
            throw error("ORDEN_NO_ACTIVA","La orden de esta cabecera no está activa");
    }

    private void registrar(TrabajoCabecera t, Usuario usuario, String nota) {
        historial.registrar(t.getOrden(), t.getOrden().getEstado(), usuario, nota);
    }

    private Map<String,Object> dto(TrabajoCabecera t, List<EvidenciaCabeceraRepository.Resumen> fotos) {
        Orden o = t.getOrden();
        Map<String,Object> d = new LinkedHashMap<>();
        d.put("id", t.getId());
        d.put("ordenId", o.getId());
        d.put("orden", o.getNumero());
        d.put("fechaEntrega", o.getFechaEntrega());
        d.put("prioridad", o.getPrioridad());
        d.put("modelo", t.getModeloCabecera());
        d.put("medida", t.getMedida());
        d.put("material", t.getMaterial());
        d.put("unidades", t.getUnidades());
        d.put("estado", t.getEstado());
        d.put("trabajadorId", t.getTrabajador()==null ? null : t.getTrabajador().getId());
        d.put("trabajador", t.getTrabajador()==null ? null : t.getTrabajador().getNombre());
        d.put("asignadoEn", t.getAsignadoEn());
        d.put("motivoRechazo", t.getMotivoRechazo());
        d.put("verificadoPor", t.getVerificadoPor()==null ? null : t.getVerificadoPor().getNombre());
        d.put("verificadoEn", t.getVerificadoEn());
        d.put("montoUnitario", t.getMontoUnitario());
        d.put("monto", t.getMonto());
        d.put("pagadoEn", t.getPagadoEn());
        d.put("referenciaPago", t.getReferenciaPago());
        d.put("fotos", fotos.stream().map(f -> {
            Map<String,Object> m = new LinkedHashMap<>();
            m.put("id", f.getId()); m.put("subidoEn", f.getSubidoEn()); m.put("subidoPor", f.getSubidoPor());
            m.put("resultado", f.getResultado()); m.put("nota", f.getNota());
            return m;
        }).toList());
        return d;
    }

    private Map<String,Object> trabajadorDto(Trabajador w) {
        return Map.of("id",w.getId(),"nombre",w.getNombre(),"area",w.getArea(),"activo",w.getActivo());
    }
    private Map<String,Object> tarifaDto(TarifaCabecera t) {
        Map<String,Object> d = new LinkedHashMap<>();
        d.put("id",t.getId()); d.put("modeloCabecera",t.getModeloCabecera()); d.put("medida",t.getMedida()); d.put("material",t.getMaterial());
        d.put("montoUnitario",t.getMontoUnitario()); d.put("vigenteDesde",t.getVigenteDesde()); d.put("vigenteHasta",t.getVigenteHasta());
        return d;
    }
    private BigDecimal suma(List<TrabajoCabecera> lista) { return lista.stream().map(TrabajoCabecera::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add); }
    private String dinero(BigDecimal valor) { return "$" + String.format(Locale.forLanguageTag("es-PE"), "%,.2f", valor); }
    private BusinessException error(String c, String m) { return new BusinessException(c, m); }
}
