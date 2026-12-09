package com.carlosalbertoxw.ollin.actividades.domain.model

/**
 * Los iconos que puede llevar un ambito. Es una lista cerrada por la misma
 * razon que la paleta de colores: un ambito se reconoce de un vistazo en los
 * filtros y en la analitica, y eso pide pocos simbolos y bien distintos.
 *
 * Se guarda por nombre en la base, asi que **un nombre no se cambia nunca**;
 * reordenar o agregar es libre. El dibujo de cada uno vive en la interfaz
 * (`iconoDe`), que es la unica que sabe de Compose.
 */
enum class IconoAmbito(val etiqueta: String) {
    MALETIN("Trabajo"),
    CORRER("Correr"),
    PESAS("Ejercicio"),
    REPETIR("Hábito"),
    MEDITAR("Bienestar"),
    LIBRO("Lectura"),
    ESCUELA("Estudio"),
    CODIGO("Código"),
    PINCEL("Arte"),
    MUSICA("Música"),
    CASA("Hogar"),
    FAMILIA("Familia"),
    GRUPO("Amigos"),
    CORAZON("Pareja"),
    MASCOTA("Mascotas"),
    COMIDA("Comida"),
    SALUD("Salud"),
    DINERO("Dinero"),
    VIAJE("Viajes"),
    ESTRELLA("Otro");

    companion object {
        /** Un nombre que ya no existe cae en [ESTRELLA] en vez de tumbar la lectura. */
        fun desdeNombre(nombre: String?): IconoAmbito =
            entries.firstOrNull { it.name == nombre } ?: ESTRELLA
    }
}

/** Las tres situaciones en las que puede estar un registro. */
enum class EstadoActividad(val etiqueta: String) {
    PENDIENTE("Pendiente"),
    EN_CURSO("En curso"),
    COMPLETADO("Completado")
}

/**
 * Cada cuando se espera cumplir un habito.
 *
 * Las tres primeras se apoyan en el calendario semanal. Las dos ultimas cuentan
 * desde una fecha ancla, y son las que permiten lo que no cabe en una semana:
 * cada quince dias, cada mes, cada dos meses o cada cuando se te ocurra.
 */
enum class Frecuencia(val etiqueta: String) {
    DIARIA("Todos los días"),
    DIAS_ELEGIDOS("Días elegidos"),
    SEMANAL("Cierto número por semana"),
    CADA_DIAS("Cada tantos días"),
    CADA_MESES("Cada tantos meses");

    /** Cierto si la cadencia se cuenta desde una fecha ancla y no por semana. */
    val esPeriodica: Boolean get() = this == CADA_DIAS || this == CADA_MESES
}

/**
 * Desde donde se cuenta el siguiente ciclo de una cadencia periodica.
 *
 * La diferencia solo importa cuando algo se hace tarde, y entonces importa
 * mucho. Hay habitos donde manda la **fecha** —la renta, el pago del dia 1: si
 * se paga el 3, el siguiente sigue siendo el 1 del mes que viene— y otros donde
 * manda el **intervalo** —cambiar el filtro cada quince dias: si se cambio con
 * cinco de retraso, los quince siguientes empiezan ese dia, no antes—.
 *
 * Solo aplica a [Frecuencia.CADA_DIAS] y [Frecuencia.CADA_MESES]. Las demas
 * cadencias van pegadas al calendario semanal y no tienen de donde recontar.
 */
enum class ModoCiclo(val etiqueta: String, val descripcion: String) {
    /**
     * Fechas fijas desde el ancla: `ancla + n × intervalo`. Hacerlo tarde no
     * mueve nada, asi que dos retrasos seguidos no van corriendo el calendario.
     */
    CALENDARIO(
        "Fechas fijas",
        "Cuenta desde la fecha de inicio. Hacerlo tarde no mueve las siguientes."
    ),

    /**
     * El intervalo empieza a correr en cada cumplimiento. Un habito cada quince
     * dias hecho con cinco de retraso vuelve a tocar quince dias despues de ese
     * dia, no diez.
     */
    DESDE_ULTIMO(
        "Desde que lo hice",
        "El intervalo vuelve a empezar cada vez que lo cumples."
    )
}

/**
 * Quita acentos y mayusculas para comparar nombres escritos de dos maneras.
 * "Reunion" y "reunión" deben caer en la misma categoria.
 */
fun String.normalizaClave(): String = trim()
    .lowercase()
    .replace('á', 'a').replace('é', 'e').replace('í', 'i')
    .replace('ó', 'o').replace('ú', 'u').replace('ü', 'u')
    .replace('ñ', 'n')
    .replace(Regex("\\s+"), " ")
