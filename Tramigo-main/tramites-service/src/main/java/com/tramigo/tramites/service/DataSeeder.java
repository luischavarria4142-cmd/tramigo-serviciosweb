package com.tramigo.tramites.service;

import com.tramigo.tramites.model.Tramite;
import com.tramigo.tramites.repository.TramiteRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Carga el catálogo inicial de trámites y bancos con sus guías paso a paso.
 * Si ya existen registros previos sin guía, completa sus campos informativos.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final String BANCOS = "cuenta-bancaria";

    private final TramiteRepository tramiteRepository;
    private final boolean seedEnabled;

    public DataSeeder(TramiteRepository tramiteRepository,
                      @Value("${tramigo.seed.enabled:true}") boolean seedEnabled) {
        this.tramiteRepository = tramiteRepository;
        this.seedEnabled = seedEnabled;
    }

    @Override
    public void run(String... args) {
        if (!seedEnabled) {
            return;
        }

        List<Tramite> catalogo = construirCatalogo();
        if (tramiteRepository.count() == 0) {
            tramiteRepository.saveAll(catalogo);
            System.out.println("Catálogo inicial de trámites cargado: " + catalogo.size() + " registros.");
            return;
        }

        Map<String, Tramite> porSlug = catalogo.stream()
                .collect(Collectors.toMap(Tramite::getSlug, t -> t));

        List<Tramite> existentes = tramiteRepository.findAll();
        boolean huboCambios = false;
        for (Tramite t : existentes) {
            Tramite semilla = porSlug.get(t.getSlug());
            if (semilla != null && (t.getPasos() == null || t.getPasos().isBlank())) {
                t.setCosto(semilla.getCosto());
                t.setTiempoEstimado(semilla.getTiempoEstimado());
                t.setEnlaceOficial(semilla.getEnlaceOficial());
                t.setTelefonoContacto(semilla.getTelefonoContacto());
                t.setRequisitos(semilla.getRequisitos());
                t.setPasos(semilla.getPasos());
                huboCambios = true;
            }
        }
        if (huboCambios) {
            tramiteRepository.saveAll(existentes);
        }
    }

    private List<Tramite> construirCatalogo() {
        String ic = "/static/img/icons/";
        String bk = "/static/img/bancos/";
        String T = Tramite.TIPO_TRAMITE;
        String B = Tramite.TIPO_BANCO;

        return List.of(
                new Tramite("ine", "Credencial para Votar (INE)", "Identidad",
                        "Guía para sacar tu INE por primera vez, renovarla por pérdida o vencimiento, o actualizar tu domicilio.",
                        ic + "ine.png", "/guia_ine", T, null, 1)
                        .conGuia("Gratuito", "10 a 15 días hábiles", "https://www.ine.mx", "800 433 2000",
                                "Acta de Nacimiento original\nComprobante de domicilio reciente (máximo 3 meses)\nIdentificación oficial con fotografía vigente",
                                "Reúne tus 3 documentos en original.\nAgenda una cita en www.ine.mx o llamando al 800 433 2000.\nAcude al módulo del INE el día de tu cita para toma de foto, huellas y firma.\nConserva tu comprobante y recoge tu credencial cuando esté lista."),

                new Tramite("acta", "Acta de Nacimiento", "Documentos",
                        "Aprende a descargar e imprimir tu copia certificada del acta de nacimiento en línea de forma oficial.",
                        ic + "acta.png", "/guia_acta", T, null, 2)
                        .conGuia("Variable según estado ($50 - $200 MXN)", "Inmediato en línea", "https://www.gob.mx/ActaNacimiento/", "55 5174 8160",
                                "CURP o datos completos de registro (nombre, fecha y entidad)\nTarjeta de débito/crédito o formato de pago referenciado",
                                "Ingresa al portal oficial www.gob.mx/ActaNacimiento/.\nBusca tu acta con tu CURP o datos personales.\nVerifica que todos tus datos sean correctos antes de pagar.\nRealiza el pago en línea y descarga tu PDF oficial para imprimirlo."),

                new Tramite("curp", "CURP", "Documentos",
                        "Consulta, descarga e imprime tu Clave Única de Registro de Población (CURP) de manera gratuita.",
                        ic + "curp.png", "/guia_curp", T, null, 3)
                        .conGuia("Gratuito", "Inmediato", "https://www.gob.mx/curp/", "55 5128 1111",
                                "Clave CURP de 18 caracteres o nombre completo, fecha y lugar de nacimiento",
                                "Entra al portal oficial www.gob.mx/curp/.\nElige buscar por CURP o por datos personales.\nCompleta la verificación y presiona Buscar.\nDescarga e imprime la constancia certificada en formato PDF."),

                new Tramite(BANCOS, "Apertura de Cuenta Bancaria", "Finanzas",
                        "Qué documentos llevar y cómo abrir una cuenta básica en bancos populares como BBVA, Banamex o Santander.",
                        ic + "tarjetas.png", "/categorias_bancos", T, null, 4)
                        .conGuia("Sin costo de apertura en cuentas básicas", "15 a 45 minutos", "https://www.gob.mx/condusef", "55 5340 0999",
                                "Identificación oficial vigente (INE o pasaporte)\nComprobante de domicilio reciente\nTeléfono celular y correo electrónico activo",
                                "Elige el banco que mejor se adapte a tus necesidades.\nRevisa si la cuenta permite apertura 100% desde la app o en sucursal.\nTen a la mano tu INE vigente y comprobante de domicilio.\nCompleta el registro, crea tu NIP y activa la banca móvil."),

                new Tramite("pasaporte", "Pasaporte Mexicano (SRE)", "Viajes",
                        "Cómo agendar tu cita en la Secretaría de Relaciones Exteriores y cuánto cuesta el pasaporte vigente.",
                        ic + "passport.png", "/guia_pasaporte", T, null, 5)
                        .conGuia("Según vigencia (3, 6 o 10 años)", "Entrega el mismo día o en 3 días", "https://citas.sre.gob.mx/", "55 8932 4827",
                                "Acta de Nacimiento o carta de naturalización\nIdentificación oficial vigente (INE)\nComprobante de pago de derechos bancario\nHoja de confirmación de cita",
                                "Crea una cuenta y agenda tu cita en citas.sre.gob.mx o al 55 8932 4827.\nDescarga la línea de captura y paga los derechos en un banco autorizado.\nPreséntate en la oficina de la SRE 15 minutos antes con tus documentos originales.\nRealiza la captura de biométricos y recibe tu pasaporte."),

                new Tramite("inapam", "Tarjeta INAPAM", "Adultos Mayores",
                        "Tramita tu credencial del INAPAM a los 60 años para obtener descuentos en medicinas, transporte y más.",
                        ic + "inapam.png", "/guia_inapam", T, null, 6)
                        .conGuia("Gratuito", "Entrega el mismo día", "https://www.gob.mx/inapam", "800 639 4264",
                                "Tener 60 años cumplidos\nIdentificación oficial vigente\nCURP y Acta de Nacimiento\nComprobante de domicilio reciente\n2 fotografías tamaño infantil",
                                "Ubica el módulo del Bienestar/INAPAM más cercano a tu domicilio.\nReúne tus documentos en original y copia.\nAcude al módulo en horario de atención (lunes a sábado).\nRecibe tu credencial el mismo día sin costo."),

                new Tramite("licencia", "Licencia de Conducir", "Vehicular",
                        "Requisitos generales para obtener o renovar tu licencia de automovilista particular en tu estado.",
                        ic + "licencia.png", "/guia_licencia", T, null, 7)
                        .conGuia("Variable por estado y vigencia", "1 día con cita", "https://www.gob.mx", "Locatel / portal estatal",
                                "Identificación oficial vigente\nComprobante de domicilio reciente\nComprobante de pago de derechos\nAprobar examen teórico/práctico (primera vez)",
                                "Consulta el portal de movilidad de tu estado y genera la línea de pago.\nAgenda tu cita en el módulo de licencias.\nPresenta tus documentos, realiza la evaluación médica/práctica si aplica.\nRecibe tu licencia impresa o digital."),

                new Tramite("rfc", "RFC (Inscripción al SAT)", "Documentos",
                        "Cómo obtener tu Registro Federal de Contribuyentes por primera vez para tu vida laboral.",
                        ic + "rfc.png", "/guia_rfc", T, null, 8)
                        .conGuia("Gratuito", "El mismo día con cita", "https://citas.sat.gob.mx/", "55 6272 2728",
                                "CURP vigente\nIdentificación oficial vigente (INE o pasaporte)\nComprobante de domicilio fiscal\nAcuse de preinscripción (si aplica)",
                                "Ingresa a citas.sat.gob.mx y agenda en el servicio 'Inscripción al Padrón de Contribuyentes'.\nPrepara tu CURP, identificación y comprobante de domicilio.\nAcude puntualmente a la oficina del SAT seleccionada.\nRecibe tu Constancia de Situación Fiscal con tu RFC."),

                new Tramite("cedula", "Cédula Profesional", "Documentos",
                        "Trámite de la cédula electrónica oficial para egresados de licenciatura o posgrado.",
                        ic + "diploma.png", "/guia_cedula", T, null, 9)
                        .conGuia("Pago federal de derechos vigente", "En línea (mismo día)", "https://www.gob.mx/cedulaprofesional", "55 3601 7599",
                                "CURP\ne.firma (FIEL) vigente emitida por el SAT\nTítulo profesional electrónico registrado por tu institución\nTarjeta bancaria para pago en línea",
                                "Verifica que tu escuela haya registrado tu título electrónico ante la DGP.\nEntra a www.gob.mx/cedulaprofesional.\nIngresa tu CURP, valida con tu e.firma y realiza el pago en línea.\nDescarga inmediatamente tu Cédula Profesional Electrónica."),

                new Tramite("visa", "Visa Americana (B1/B2)", "Viajes",
                        "Pasos para llenar el formulario DS-160 y agendar tu cita en el consulado de EE.UU.",
                        ic + "passport.png", "/guia_visa", T, null, 10)
                        .conGuia("$185 USD (tarifa consular MRV)", "Variable según disponibilidad de citas", "https://ais.usvisa-info.com/es-mx/niv", "Centro de Atención a Solicitantes",
                                "Pasaporte mexicano vigente\nConfirmación del formulario DS-160\nComprobante de pago de tarifa consular\nDocumentos de arraigo (empleo, estudios, ingresos)",
                                "Llena el formulario DS-160 en línea y guarda la hoja de confirmación con código de barras.\nCrea tu perfil en ais.usvisa-info.com y paga la tarifa consular.\nAgenda cita en el CAS (huellas/foto) y en el Consulado (entrevista).\nAsiste a tus citas con pasaporte vigente y documentos de respaldo."),

                new Tramite("militar", "Cartilla Militar", "Identidad",
                        "Requisitos para jóvenes de clase y remisos, incluyendo el sorteo y la liberación de la cartilla.",
                        ic + "militar.png", "/guia_militar", T, null, 11)
                        .conGuia("Gratuito", "Proceso anual (alistamiento a liberación)", "https://www.gob.mx/sedena", "Junta Municipal de Reclutamiento",
                                "Acta de Nacimiento original\nCURP y comprobante de domicilio\nComprobante de estudios\n4 fotografías recientes para cartilla militar",
                                "Acude a la Junta Municipal o Alcaldía entre enero y octubre para tramitar tu precartilla.\nParticipa en el sorteo anual en noviembre.\nEntrega tu cartilla en enero del año siguiente en el centro de adiestramiento.\nRecoge tu cartilla liberada en diciembre."),

                // Bancos de categorias_bancos.html
                new Tramite("bbva", "BBVA", "Finanzas",
                        "Líder en banca digital. Guía para cuenta de ahorros y nómina.",
                        bk + "bbva.png", "/guia_bbva", B, BANCOS, 1)
                        .conGuia("Sin comisión por apertura (Cuenta Libretón Básica)", "15 minutos en app / 30 en sucursal", "https://www.bbva.mx", "55 5226 2663",
                                "INE vigente\nComprobante de domicilio\nTeléfono celular con app BBVA",
                                "Descarga la app BBVA México o acude a sucursal.\nSelecciona 'Abrir una cuenta' y captura tu INE.\nValida tu identidad con selfie y datos personales.\nActiva tu tarjeta digital de inmediato."),

                new Tramite("citibanamex", "Citibanamex", "Finanzas",
                        "Tradición y respaldo. Requisitos para Cuenta Priority y básica.",
                        bk + "citibanamex.png", "/guia_citibanamex", B, BANCOS, 2)
                        .conGuia("Sin costo de apertura en cuenta básica", "20 a 40 minutos", "https://www.banamex.com", "55 1226 2639",
                                "INE o pasaporte vigente\nComprobante de domicilio (máx. 3 meses)\nCorreo electrónico y número celular",
                                "Acude a sucursal o inicia solicitud en línea.\nPresenta tu identificación y comprobante de domicilio.\nFirma tu contrato y recibe tu tarjeta de débito.\nDescarga Citibanamex Móvil para activarla."),

                new Tramite("santander", "Santander", "Finanzas",
                        "Innovación constante. Pasos para abrir tu cuenta Santander LikeU.",
                        bk + "santander.png", "/guia_santander", B, BANCOS, 3)
                        .conGuia("Sin anualidad cumpliendo requisitos digitales", "20 minutos", "https://www.santander.com.mx", "55 5169 4300",
                                "INE vigente\nComprobante de domicilio\nCelular inteligente y correo electrónico",
                                "Ingresa a santander.com.mx o SuperMóvil.\nElige la cuenta débito LikeU o Básica.\nValida tu INE y datos de contacto.\nConfigura tu SuperToken y empieza a operar."),

                new Tramite("banco-azteca", "Banco Azteca", "Finanzas",
                        "Accesibilidad total. Guía para Guardadito y nómina.",
                        bk + "banco_azteca.png", "/guia_banco_azteca", B, BANCOS, 4)
                        .conGuia("Desde $1 MXN de depósito inicial (Guardadito)", "15 minutos", "https://www.bancoazteca.com.mx", "55 5447 8810",
                                "Identificación oficial vigente (INE)\nComprobante de domicilio\nCelular para app Banco Azteca",
                                "Acude a cualquier sucursal (abiertas los 365 días) o descarga la app.\nPresenta tu INE y comprobante de domicilio.\nRealiza el depósito mínimo inicial.\nRecibe tu tarjeta y activa la banca digital."),

                new Tramite("banorte", "Banorte", "Finanzas",
                        "El banco fuerte de México. Requisitos para Enlace Personal.",
                        bk + "banorte.png", "/guia_banorte", B, BANCOS, 5)
                        .conGuia("Sin comisión por apertura", "25 a 40 minutos", "https://www.banorte.com", "81 8156 9600",
                                "INE vigente\nComprobante de domicilio reciente\nCURP y RFC (opcional)",
                                "Solicita Enlace Personal o Cuenta Fácil desde Banorte Móvil o sucursal.\nPresenta tu INE y comprobante de domicilio.\nFirma tu contrato y genera tu NIP.\nActiva Banorte Móvil para transferencias SPEI.")
        );
    }
}
