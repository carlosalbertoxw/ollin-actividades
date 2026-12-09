package com.carlosalbertoxw.ollin.actividades.data.db

import com.carlosalbertoxw.ollin.actividades.domain.model.IconoAmbito
import com.carlosalbertoxw.ollin.actividades.domain.model.normalizaClave

/**
 * Catalogo inicial. Una app de registro que abre vacia obliga a inventar la
 * taxonomia antes de poder anotar nada, y ahi es donde se abandona. Todo esto
 * —ambitos, unidades y categorias— se puede renombrar, archivar o borrar sin
 * consecuencias.
 *
 * Los cuatro ambitos y las nueve unidades son los que estaban fijos en el
 * codigo hasta la version 3 de la base; la migracion a la 4 los escribe con
 * los mismos nombres para quien ya tenia la app.
 */
object Semilla {

    data class PlantillaAmbito(
        val nombre: String,
        val colorHex: String,
        val icono: IconoAmbito,
        val metaMinutos: Int?
    )

    val AMBITOS: List<PlantillaAmbito> = listOf(
        // Una jornada completa de trabajo.
        PlantillaAmbito("Trabajo", "#3D6DB5", IconoAmbito.MALETIN, 300),
        // La OMS sugiere 150 minutos de movimiento a la semana.
        PlantillaAmbito("Actividad física", "#2F9E6E", IconoAmbito.CORRER, 30),
        PlantillaAmbito("Hábito", "#E9A13B", IconoAmbito.REPETIR, null),
        PlantillaAmbito("Personal", "#C4453F", IconoAmbito.MEDITAR, null)
    )

    data class PlantillaUnidad(val nombre: String, val abreviatura: String, val decimales: Int)

    val UNIDADES: List<PlantillaUnidad> = listOf(
        PlantillaUnidad("Kilómetros", "km", 2),
        PlantillaUnidad("Metros", "m", 0),
        PlantillaUnidad("Pasos", "pasos", 0),
        PlantillaUnidad("Repeticiones", "reps", 0),
        PlantillaUnidad("Series", "series", 0),
        PlantillaUnidad("Calorías", "kcal", 0),
        PlantillaUnidad("Páginas", "págs", 0),
        PlantillaUnidad("Vasos", "vasos", 0),
        PlantillaUnidad("Tareas", "tareas", 0)
    )

    /** [ambito] es el nombre de uno de [AMBITOS]. */
    data class PlantillaCategoria(val nombre: String, val ambito: String, val colorHex: String)

    val CATEGORIAS: List<PlantillaCategoria> = listOf(
        PlantillaCategoria("Enfoque profundo", "Trabajo", "#3D6DB5"),
        PlantillaCategoria("Reuniones", "Trabajo", "#5B87C9"),
        PlantillaCategoria("Correo y administración", "Trabajo", "#7BA0D6"),
        PlantillaCategoria("Aprendizaje", "Trabajo", "#9BB9E3"),

        PlantillaCategoria("Correr", "Actividad física", "#2F9E6E"),
        PlantillaCategoria("Gimnasio", "Actividad física", "#48B183"),
        PlantillaCategoria("Caminata", "Actividad física", "#6FCFA1"),
        PlantillaCategoria("Movilidad y estiramiento", "Actividad física", "#95DDBB"),

        PlantillaCategoria("Lectura", "Hábito", "#E9A13B"),
        PlantillaCategoria("Meditación", "Hábito", "#F0B563"),
        PlantillaCategoria("Hidratación", "Hábito", "#F5C57E"),
        PlantillaCategoria("Descanso", "Hábito", "#F8D7A5"),

        PlantillaCategoria("Familia", "Personal", "#C4453F"),
        PlantillaCategoria("Ocio", "Personal", "#D46B66"),
        PlantillaCategoria("Hogar", "Personal", "#E08C88"),
        PlantillaCategoria("Traslados", "Personal", "#EBADAA")
    )
}

/**
 * Deja el catalogo listo la primera vez que corre la app. Es idempotente: si ya
 * hay categorias, no toca nada.
 *
 * Los ambitos y las unidades se siembran solo junto con las categorias, en la
 * instalacion nueva. Quien viene de la version 3 ya los tiene, porque los
 * escribio la migracion; y quien borro todas sus unidades a proposito no debe
 * verlas reaparecer al abrir la app.
 */
class Sembrador(
    private val categoriaDao: CategoriaDao,
    private val ambitoDao: AmbitoDao,
    private val unidadDao: UnidadDao
) {

    suspend fun sembrarSiHaceFalta() {
        if (categoriaDao.cuenta() > 0) return

        if (ambitoDao.cuenta() == 0) {
            Semilla.AMBITOS.forEachIndexed { indice, plantilla ->
                ambitoDao.inserta(
                    Ambito(
                        nombre = plantilla.nombre,
                        colorHex = plantilla.colorHex,
                        icono = plantilla.icono,
                        metaMinutos = plantilla.metaMinutos,
                        orden = indice
                    )
                )
            }
        }
        if (unidadDao.cuenta() == 0) {
            Semilla.UNIDADES.forEachIndexed { indice, plantilla ->
                unidadDao.inserta(
                    Unidad(
                        nombre = plantilla.nombre,
                        abreviatura = plantilla.abreviatura,
                        decimales = plantilla.decimales,
                        orden = indice
                    )
                )
            }
        }

        val ambitos = ambitoDao.todos().associateBy { it.nombre.normalizaClave() }
        Semilla.CATEGORIAS.forEachIndexed { indice, plantilla ->
            categoriaDao.inserta(
                Categoria(
                    nombre = plantilla.nombre,
                    ambitoId = ambitos[plantilla.ambito.normalizaClave()]?.id,
                    colorHex = plantilla.colorHex,
                    orden = indice
                )
            )
        }
    }
}
