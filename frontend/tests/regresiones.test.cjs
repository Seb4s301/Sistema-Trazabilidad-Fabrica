const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const ts = require('typescript');
const crypto = require('node:crypto').webcrypto;

class HttpHeaders {
  constructor(valores = {}) { this.valores = new Map(Object.entries(valores)); }
  set(k, v) { const h = new HttpHeaders(); h.valores = new Map(this.valores); h.valores.set(k, v); return h; }
  get(k) { return this.valores.has(k) ? this.valores.get(k) : null; }
}

function load(file, service = {}, globals = {}) {
  const exports = {};
  const core = {
    ChangeDetectionStrategy: { Eager: 0, OnPush: 1 },
    Component: () => () => {}, Injectable: () => () => {}, Input: () => () => {}, Output: () => () => {},
    EventEmitter: class { emit() {} }, inject: () => service
  };
  const code = ts.transpileModule(fs.readFileSync(path.join(__dirname, '../src/app', file), 'utf8'), {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, experimentalDecorators: true }
  }).outputText;
  vm.runInNewContext(code, { exports, require: name => name === '@angular/core' ? core : name === 'rxjs' ? require('rxjs') : name === '@angular/common/http' ? { HttpHeaders } : name.includes('environments/environment') ? { environment: { apiBaseUrl: '/api/v1' } } : {}, Date, Number, Set, Map, crypto, atob, TextDecoder, history: {}, alert() {}, ...globals });
  return exports;
}

test('la búsqueda de órdenes filtra por modelo y número', () => {
  const { OrdenesComponent } = load('features/ordenes/ordenes.component.ts');
  const c = new OrdenesComponent();
  c.ordenes = [{ numero: 'OP-1', modelo: 'Comfort', estado: 'borrador' }, { numero: 'OP-2', modelo: 'Eco', estado: 'calidad' }];
  c.busqueda = 'COMFORT';
  assert.equal(c.ordenesFiltradas.length, 1);
  c.busqueda = 'OP-2';
  assert.equal(c.ordenesFiltradas[0].modelo, 'Eco');
});

test('el filtro de despacho usa la fecha real y preserva cancelados', () => {
  const { DespachoComponent } = load('features/despacho/despacho.component.ts');
  const c = new DespachoComponent();
  c.despachos = [{ fecha_salida: '2026-11-13', estado: 'cancelado' }, { fecha_salida: '2026-11-12', estado: 'entregado' }];
  c.filtroFecha = '2026-11-13';
  assert.equal(c.despachosFiltrados.length, 1);
  assert.equal(c.estadoLabel(c.despachosFiltrados[0].estado), 'Cancelado');
  assert.equal(c.claseEstado('cancelado'), 'pill-danger');
});

test('el modal de despacho se reinicia con el estado de cada despacho', () => {
  const { EstadoDespachoModalComponent } = load('features/despacho/estado-despacho-modal.component.ts');
  const c = new EstadoDespachoModalComponent();
  c.visible = true;
  c.despacho = { estado: 'entregado' }; c.ngOnChanges();
  assert.equal(c.nuevoEstado, 'entregado');
  c.nuevoEstado = 'cancelado';
  c.despacho = { estado: 'transito' }; c.ngOnChanges();
  assert.equal(c.nuevoEstado, 'transito');
});

test('programar despacho requiere guía y horas y rechaza entregar antes de salir', () => {
  let guardados = 0;
  const { ProgramarDespachoComponent } = load('features/despacho/programar-despacho.component.ts', {
    crear: () => { guardados++; return { subscribe() {} }; }
  });
  const c = new ProgramarDespachoComponent();
  c.lotes = [{ id: 'lote', seleccionado: true, completo: false, cantidad: 2, disponibles: 3 }];
  c.datos.horaSalida = '10:00'; c.datos.horaEntregaEstimada = '09:00';
  assert.equal(c.valido, false);
  c.datos.guiaRemision = { nombre: 'guia.pdf', contenidoBase64: 'JVBERi0=' };
  c.guardar();
  assert.match(c.error, /anterior a la salida/);
  assert.equal(guardados, 0);
  c.datos.horaEntregaEstimada = '10:00:00';
  c.guardar();
  assert.equal(guardados, 1);
});

test('la carga de guía rechaza extensiones, tamaño y contenido que no sea PDF', async () => {
  const { ProgramarDespachoComponent } = load('features/despacho/programar-despacho.component.ts');
  const c = new ProgramarDespachoComponent();
  for (const archivo of [
    { name: 'guia.txt', size: 20 },
    { name: 'guia.pdf', size: 6 * 1024 * 1024 },
    { name: 'guia.pdf', size: 20, slice: () => ({ arrayBuffer: async () => new TextEncoder().encode('falso').buffer }) }
  ]) {
    const input = { files: [archivo], value: 'archivo' };
    await c.seleccionarGuia({ target: input });
    assert.ok(c.errorGuia);
    assert.equal(c.datos.guiaRemision, undefined);
    assert.equal(c.leyendoGuia, false);
  }
});

test('el modal de avance borra notas y resultados del lote anterior', () => {
  const { AvanceLoteModalComponent } = load('features/produccion/avance-lote-modal.component.ts');
  const c = new AvanceLoteModalComponent();
  c.visible = true; c.lote = { id: 'nuevo' };
  c.avance = { notas: 'viejas', resultado: 'rechazado', area_destino: 'Tapizado' };
  c.ngOnChanges();
  assert.equal(c.avance.notas, ''); assert.equal(c.avance.resultado, ''); assert.equal(c.avance.lote_id, 'nuevo');
});

test('la fecha de hoy es válida y la cantidad debe ser entera', () => {
  const { NuevaOrdenComponent } = load('features/ordenes/nueva/nueva.component.ts', {
    getCatalogos: () => ({ subscribe() {} }), getUsuario: () => null
  });
  const c = new NuevaOrdenComponent();
  const hoy = new Date();
  c.fechaEntrega = [hoy.getFullYear(), String(hoy.getMonth() + 1).padStart(2, '0'), String(hoy.getDate()).padStart(2, '0')].join('-');
  assert.equal(c.fechaPasada, false);
  c.modeloId = 'modelo'; c.cantidad = 1.5; c.prioridad = 'Alta';
  assert.equal(c.esCompleto, false);
  c.cantidad = 2;
  assert.equal(c.esCompleto, true);
});

const { of, throwError } = require('rxjs');
function editorService(extra = {}) {
  return { getCatalogos: () => of({ modelos: [] }), getUsuario: () => null, navigate() {}, ...extra };
}
function completarEditor(c) {
  const d = new Date(); d.setDate(d.getDate() + 3);
  c.modeloId = 'modelo'; c.cantidad = 5; c.prioridad = 'Alta';
  c.fechaEntrega = [d.getFullYear(), String(d.getMonth()+1).padStart(2,'0'), String(d.getDate()).padStart(2,'0')].join('-');
}

test('un borrador parcial conserva los campos sin definir', () => {
  let guardado;
  const servicio = editorService({ guardarBorrador: d => { guardado = d; return of({ numero: 'BORR-1' }); } });
  const { NuevaOrdenComponent } = load('features/ordenes/nueva/nueva.component.ts', servicio);
  const c = new NuevaOrdenComponent(); c.observaciones = 'Definir medidas mañana';
  assert.equal(c.esBorradorValido, true); c.guardarBorrador();
  assert.equal(guardado.modelo_id, null); assert.equal(guardado.cantidad, null);
  assert.equal(guardado.fecha_entrega, null); assert.equal(guardado.observaciones, 'Definir medidas mañana');
});

test('reintentar la creación mantiene el identificador y cambiar datos lo renueva', () => {
  const solicitudes = [];
  const servicio = editorService({ crearOrden: d => { solicitudes.push({ ...d }); return throwError(() => ({ error: { mensaje: 'Corte de conexión' } })); } });
  const { NuevaOrdenComponent } = load('features/ordenes/nueva/nueva.component.ts', servicio);
  const c = new NuevaOrdenComponent(); completarEditor(c);
  c.crearOrden(); c.crearOrden();
  assert.equal(solicitudes.length, 2); assert.equal(solicitudes[0].solicitudId, solicitudes[1].solicitudId);
  c.cantidad = 6; c.crearOrden();
  assert.notEqual(solicitudes[1].solicitudId, solicitudes[2].solicitudId);
});

test('retomar y confirmar un borrador actualiza el existente sin crear otro', () => {
  const operaciones = [];
  const servicio = editorService({
    snapshot: { paramMap: { get: () => 'BORR-1' } },
    getOrden: () => of({ id: 'id-1', numero: 'BORR-1', estado: 'borrador', cantidad: null }),
    editarBorrador: (id, datos) => { operaciones.push(['editar', id, datos.cantidad]); return of({ id }); },
    confirmarBorrador: id => { operaciones.push(['confirmar', id]); return of({ id }); }
  });
  const { NuevaOrdenComponent } = load('features/ordenes/nueva/nueva.component.ts', servicio);
  const c = new NuevaOrdenComponent(); completarEditor(c); c.crearOrden();
  assert.equal(operaciones.length, 2); assert.equal(operaciones[0][0], 'editar'); assert.equal(operaciones[1][0], 'confirmar');
  assert.equal(operaciones[0][1], 'id-1'); assert.equal(operaciones[1][1], 'id-1');
});

test('M-06: ningún token se guarda en el navegador y Recordarme se envía al backend', () => {
  class Storage { constructor() { this.items = new Map([['token', 'viejo'], ['refreshToken', 'viejo']]); } getItem(k) { return this.items.get(k) || null; } setItem(k,v) { this.items.set(k,v); } removeItem(k) { this.items.delete(k); } }
  const localStorage = new Storage(), sessionStorage = new Storage();
  const token = 'eyJhbGciOiJIUzI1NiJ9.' + Buffer.from(JSON.stringify({ exp: Math.floor(Date.now()/1000)+3600, turno: 'Turno B' })).toString('base64url') + '.firma';
  const llamadas = [];
  const http = { post: (url, body, opciones) => { llamadas.push({ url, body, opciones }); return of({ token, nombre: 'Usuario', correo: 'u@test.local', rol: 'gerente' }); } };
  const { AuthService } = load('core/auth.service.ts', {}, { localStorage, sessionStorage });
  const auth = new AuthService(http, { navigate() {} });
  assert.equal(localStorage.getItem('token'), null, 'borra tokens que dejaron versiones anteriores');
  assert.equal(sessionStorage.getItem('refreshToken'), null);
  assert.equal(auth.tieneToken(), false);

  auth.login({ correo: 'u@test.local', password: 'clave' }, true).subscribe();
  assert.equal(llamadas[0].body.recordar, true);
  assert.equal(llamadas[0].opciones.withCredentials, true, 'la cookie HttpOnly del refresh necesita credenciales');
  assert.equal(auth.getToken(), token); assert.equal(auth.tieneToken(), true);
  assert.equal(auth.getUsuario().turno, 'Turno B');
  assert.equal(localStorage.items.size + sessionStorage.items.size, 0, 'nada queda en localStorage/sessionStorage');
});

test('logout revoca en el backend con el token antes de limpiar la memoria', () => {
  const token = 'eyJhbGciOiJIUzI1NiJ9.' + Buffer.from(JSON.stringify({ exp: Math.floor(Date.now()/1000)+3600 })).toString('base64url') + '.firma';
  const llamadas = [];
  let auth;
  const http = { post: (url, body, opciones) => {
    llamadas.push({ url, opciones, tokenEnMemoria: auth.getToken() });
    return of(url.endsWith('/logout') ? null : { token, nombre: 'U', correo: 'u@test.local', rol: 'gerente' });
  } };
  const { AuthService } = load('core/auth.service.ts', {}, { localStorage: { removeItem() {} }, sessionStorage: { removeItem() {} } });
  auth = new AuthService(http, { navigate() {} });
  auth.login({ correo: 'u@test.local', password: 'clave' }).subscribe();
  auth.logout();
  const revocacion = llamadas.find(l => l.url.endsWith('/auth/logout'));
  assert.ok(revocacion, 'logout() debe llamar a /auth/logout');
  assert.equal(revocacion.tokenEnMemoria, token, 'la revocación se dispara antes de limpiar la sesión');
  assert.equal(revocacion.opciones.withCredentials, true, 'envía la cookie para que el backend la revoque y la borre');
  assert.equal(revocacion.opciones.headers.get('Authorization'), `Bearer ${token}`);
  assert.equal(revocacion.opciones.headers.get('X-Requested-With'), 'XMLHttpRequest');
  assert.equal(auth.getToken(), null); assert.equal(auth.tieneToken(), false); assert.equal(auth.getUsuario(), null);
});

test('programar permite lote completo o parcial y rechaza sobreasignar', () => {
  const enviados = [];
  const servicio = { disponibles: () => of([{ id: 'lote', codigo: 'LT-1', modelo: 'Modelo', unidades: 10, disponibles: 10 }]), crear: datos => { enviados.push(datos); return of({ codigo: 'DS-1' }); } };
  const { ProgramarDespachoComponent } = load('features/despacho/programar-despacho.component.ts', servicio);
  const c = new ProgramarDespachoComponent(); c.ngOnChanges();
  c.datos.horaSalida = '08:00'; c.datos.horaEntregaEstimada = '18:00';
  c.datos.guiaRemision = { nombre: 'guia.pdf', contenidoBase64: 'JVBERi0=' };
  const l = c.lotes[0]; l.seleccionado = true; l.completo = true; c.cambiarModo(l);
  assert.equal(c.total, 10); assert.equal(c.valido, true); c.guardar();
  assert.equal(enviados[0].lotes[0].cantidad, 10);
  l.completo = false; l.cantidad = 3; assert.equal(c.valido, true); c.guardar();
  assert.equal(enviados[1].lotes[0].cantidad, 3);
  l.cantidad = 11; assert.equal(c.valido, false);
});

test('los estados terminales de despacho no ofrecen reapertura', () => {
  const { EstadoDespachoModalComponent } = load('features/despacho/estado-despacho-modal.component.ts');
  const c = new EstadoDespachoModalComponent(); c.despacho = { estado: 'entregado' };
  assert.equal(c.estadosPermitidos.length, 1); assert.equal(c.estadosPermitidos[0], 'entregado');
  c.despacho = { estado: 'transito' };
  assert.equal(c.estadosPermitidos.includes('programado'), false); assert.equal(c.estadosPermitidos.includes('entregado'), true);
});


test('comisiones cambia de área y descarta respuestas de la selección anterior', () => {
  const solicitudes = [];
  const { ComisionesComponent } = load('features/comisiones/comisiones.component.ts', {
    getComisiones: (periodo, area, subarea) => ({ subscribe: callbacks => solicitudes.push({ area, subarea, callbacks }) }),
    // Cabeceras se consulta por trabajador, en su propio endpoint.
    comisiones: periodo => ({ subscribe: callbacks => solicitudes.push({ area: 'cabeceras', periodo, callbacks }) })
  }, {});
  // El cargador sustituye imports locales; se asigna el catálogo para esta prueba.
  const c = new ComisionesComponent();
  c.areas = load('core/services/comisiones.service.ts').AREAS_COMISION;
  c.ngOnInit();
  c.seleccionarArea('carpinteria');
  assert.equal(solicitudes[0].area, 'tapiceria');
  assert.equal(solicitudes[1].area, 'carpinteria');
  const datos = monto => ({ kpis: [], filas: [{ monto }], distribucionModelo: [], distribucionRelleno: [] });
  solicitudes[1].callbacks.next(datos(20));
  solicitudes[0].callbacks.next(datos(10));
  assert.equal(c.totalMonto, 20);
  assert.equal(c.nombreArea, 'Carpintería');
  assert.equal(c.subareas.length, 4);
  assert.equal(solicitudes[1].subarea, 'carpinteria-tarimas-1');
  c.seleccionarSubarea('carpinteria-cabeceras-2');
  assert.equal(solicitudes[2].subarea, 'carpinteria-cabeceras-2');
  assert.equal(c.nombreSeleccion, 'Carpintería - Cabeceras 2');
  solicitudes[1].callbacks.next(datos(10));
  assert.equal(c.filas.length, 0);
  solicitudes[2].callbacks.next(datos(30));
  assert.equal(c.totalMonto, 30);
  c.accionEnCurso = true;
  c.seleccionarCabeceras();
  assert.equal(c.vistaCabeceras, false);
  c.accionEnCurso = false;
  c.seleccionarArea('tapiceria');
  assert.equal(c.subareas.length, 3);
  assert.equal(c.subareaActiva, 'tapiceria-1');
  // Cabeceras ya no es un área por orden: la pestaña muestra el pago por trabajador.
  assert.equal(c.areas.some(a => a.id === 'cabeceras'), false);
  c.seleccionarCabeceras();
  assert.equal(c.vistaCabeceras, true);
  const cab = solicitudes[solicitudes.length - 1];
  assert.equal(cab.area, 'cabeceras');
  assert.equal(cab.periodo, c.periodo);
  cab.callbacks.next({ kpis: [], filas: [{ trabajadorId: 'w1', trabajador: 'Ana', total: 72, pendiente: 72, detalle: [] }] });
  assert.equal(c.trabajadores[0].trabajador, 'Ana');
  c.seleccionarArea('tapiceria');
  assert.equal(c.vistaCabeceras, false);
  assert.equal(c.trabajadores.length, 0);
});

test('cabeceras solo deja aprobar o rechazar con foto y exige motivo al rechazar', () => {
  const llamadas = [];
  const servicio = {
    tablero: () => ({ subscribe: cb => cb.next({ conteo: {}, trabajadores: [{ id: 'w1', nombre: 'Ana' }], trabajos: [
      { id: 't1', orden: 'OP-1', modelo: 'Capitoné', medida: 'Queen', material: 'Cuerina', estado: 'en_revision', trabajadorId: 'w1', trabajador: 'Ana', fotos: [] },
      { id: 't2', orden: 'OP-2', modelo: 'Lisa', medida: 'King', material: 'Tela', estado: 'por_asignar', fotos: [] }
    ] }) }),
    verificar: (id, resultado, nota) => { llamadas.push({ id, resultado, nota }); return { subscribe: cb => cb.next({}) }; },
    asignar: (id, trabajadorId) => { llamadas.push({ id, trabajadorId }); return { subscribe: cb => cb.next({}) }; },
    puedeAsignarCabeceras: () => true, puedeVerificarCabeceras: () => true
  };
  const { CabecerasComponent } = load('features/cabeceras/cabeceras.component.ts', servicio);
  const c = new CabecerasComponent();
  c.ngOnInit();
  assert.equal(c.estadoActivo, 'por_asignar');
  assert.deepEqual(c.trabajos.map(t => t.id), ['t2']);
  c.asignar(c.trabajos[0]);
  assert.equal(llamadas.length, 0, 'sin trabajador elegido no se asigna');
  c.seleccion['t2'] = 'w1';
  c.asignar(c.trabajos[0]);
  assert.deepEqual(llamadas.pop(), { id: 't2', trabajadorId: 'w1' });
  c.estadoActivo = 'en_revision';
  c.revision = c.trabajos[0];
  c.nota = '  ';
  c.verificar('rechazado');
  assert.equal(llamadas.length, 0);
  assert.match(c.error, /qué está mal/);
  c.nota = 'Medida incorrecta';
  c.verificar('rechazado');
  assert.deepEqual(llamadas.pop(), { id: 't1', resultado: 'rechazado', nota: 'Medida incorrecta' });
  assert.equal(c.revision, null);
});

test('compartir ubicación envía la posición del conductor y explica un permiso denegado', () => {
  const enviados = [];
  let respuestaGps;
  const navigator = { geolocation: { getCurrentPosition: (ok, error, opciones) => { respuestaGps = { ok, error, opciones }; } } };
  const servicio = {
    compartirUbicacion: (codigo, punto) => { enviados.push({ codigo, punto }); return { subscribe: cb => cb.next({ ...punto, registradaEn: '2026-11-29T10:00:00' }) }; }
  };
  const { DespachoComponent } = load('features/despacho/despacho.component.ts', servicio, { navigator });
  const c = new DespachoComponent();
  const d = { codigo: 'DS-1', estado: 'transito' };
  c.compartirUbicacion(d);
  assert.equal(c.compartiendo, 'DS-1');
  assert.equal(respuestaGps.opciones.enableHighAccuracy, true);
  c.compartirUbicacion(d);
  respuestaGps.ok({ coords: { latitude: -12.0464, longitude: -77.0428, accuracy: 24.6 } });
  assert.equal(enviados.length, 1, 'un segundo clic mientras se obtiene no duplica el envío');
  assert.equal(JSON.stringify(enviados[0]), JSON.stringify({ codigo: 'DS-1', punto: { lat: -12.0464, lng: -77.0428, precision: 25 } }));
  assert.equal(d.ubicacion.lat, -12.0464);
  assert.equal(c.compartiendo, null);
  c.compartirUbicacion(d);
  respuestaGps.error({ code: 1 });
  assert.match(c.errorUbicacion, /Permite el acceso/);
  assert.equal(enviados.length, 1);
});

test('compartir ubicación reintenta sin alta precisión cuando el GPS agota el tiempo', () => {
  const enviados = [];
  const pedidos = [];
  const navigator = { geolocation: { getCurrentPosition: (ok, error, opciones) => { pedidos.push({ ok, error, opciones }); } } };
  const servicio = {
    compartirUbicacion: (codigo, punto) => { enviados.push({ codigo, punto }); return { subscribe: cb => cb.next({ ...punto }) }; }
  };
  const { DespachoComponent } = load('features/despacho/despacho.component.ts', servicio, { navigator });
  const c = new DespachoComponent();
  const d = { codigo: 'DS-2', estado: 'transito' };
  c.compartirUbicacion(d);
  pedidos[0].error({ code: 3 });
  assert.equal(pedidos.length, 2, 'se reintenta una vez');
  assert.equal(pedidos[1].opciones.enableHighAccuracy, false);
  assert.equal(c.compartiendo, 'DS-2');
  pedidos[1].ok({ coords: { latitude: -12.1, longitude: -77.0, accuracy: 900 } });
  assert.equal(enviados.length, 1);
  assert.equal(c.compartiendo, null);
  assert.equal(c.errorUbicacion, '');
  c.compartirUbicacion(d);
  pedidos[2].error({ code: 3 });
  pedidos[3].error({ code: 3 });
  assert.match(c.errorUbicacion, /a tiempo/);
  assert.equal(pedidos.length, 4);
});
