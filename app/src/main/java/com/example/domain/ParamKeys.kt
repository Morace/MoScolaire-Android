package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

object ParamKeys {
    const val MINISTERE = "ministere"
    const val PAYS = "pays"
    const val DEVISE = "devise"
    const val ETABLISSEMENT = "etablissement"
    const val ADRESSE = "adresse"
    const val TELEPHONE = "telephone"
    const val DIRECTEUR = "directeur"
    const val TITRE_SIGNATAIRE = "titre_signataire"
    const val LIEU_BULLETIN = "lieu_bulletin"
    const val BAREME = "bareme"
    const val MOYENNE_PASSAGE = "moyenne_passage"
    const val SEUILS_APPRECIATION = "seuils_appreciation"
    const val SEUILS_DISTINCTIONS = "seuils_distinctions"
    const val CODE_DEBLOCAGE_HASH = "code_deblocage_hash"
    const val THEME = "theme"
    const val POLICE = "police"
    const val TAILLE_POLICE = "taille_police"
    const val DERNIERE_SAUVEGARDE = "derniere_sauvegarde"

    const val DEFAULT_UNLOCK_CODE = "Momo"
}

data class SeuilAppreciation(
    val minInclusive: String,
    val label: String
)

data class SeuilsDistinctions(
    val tableauHonneurMin: String = "12",
    val encouragementsMin: String = "14",
    val felicitationsMin: String = "16",
    val avertissementTravailMin: String = "7",
    val avertissementTravailMaxExclu: String = "9",
    val blameTravailMaxExclu: String = "7"
)

data class SchoolSettings(
    val ministere: String = "Ministère des Enseignements Secondaire, Technique et de la Formation Professionnelle",
    val pays: String = "RÉPUBLIQUE DU BÉNIN",
    val devise: String = "Fraternité - Justice - Travail",
    val etablissement: String = "CEG MoScolaire",
    val adresse: String = "B.P. 000 Cotonou, Bénin",
    val telephone: String = "+229 01 00 00 00 00",
    val directeur: String = "",
    val titreSignataire: String = "Le Directeur",
    val lieuBulletin: String = "Cotonou",
    val bareme: String = "20",
    val moyennePassage: String = "10",
    val theme: String = "clair",
    val police: String = "moderne",
    val taillePolice: String = "normale",
    val derniereSauvegarde: String = "",
    val seuilsAppreciation: List<SeuilAppreciation> = defaultAppreciations(),
    val seuilsDistinctions: SeuilsDistinctions = SeuilsDistinctions()
) {
    companion object {
        fun defaultAppreciations(): List<SeuilAppreciation> = listOf(
            SeuilAppreciation("18", "Excellent"),
            SeuilAppreciation("16", "Très bien"),
            SeuilAppreciation("14", "Bien"),
            SeuilAppreciation("12", "Assez bien"),
            SeuilAppreciation("10", "Passable"),
            SeuilAppreciation("8", "Insuffisant"),
            SeuilAppreciation("7", "Faible"),
            SeuilAppreciation("0", "Très faible")
        )

        fun appreciationToJson(list: List<SeuilAppreciation>): String {
            val arr = JSONArray()
            list.forEach { item ->
                arr.put(JSONObject().apply {
                    put("min", item.minInclusive)
                    put("label", item.label)
                })
            }
            return arr.toString()
        }

        fun appreciationFromJson(raw: String?): List<SeuilAppreciation> {
            if (raw.isNullOrBlank()) return defaultAppreciations()
            return try {
                val arr = JSONArray(raw)
                val out = mutableListOf<SeuilAppreciation>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    out.add(SeuilAppreciation(obj.optString("min", "0"), obj.optString("label", "")))
                }
                if (out.isEmpty()) defaultAppreciations() else out
            } catch (_: Exception) {
                defaultAppreciations()
            }
        }

        fun distinctionsToJson(d: SeuilsDistinctions): String = JSONObject().apply {
            put("th", d.tableauHonneurMin)
            put("enc", d.encouragementsMin)
            put("fel", d.felicitationsMin)
            put("avMin", d.avertissementTravailMin)
            put("avMax", d.avertissementTravailMaxExclu)
            put("blMax", d.blameTravailMaxExclu)
        }.toString()

        fun distinctionsFromJson(raw: String?): SeuilsDistinctions {
            if (raw.isNullOrBlank()) return SeuilsDistinctions()
            return try {
                val obj = JSONObject(raw)
                SeuilsDistinctions(
                    tableauHonneurMin = obj.optString("th", "12"),
                    encouragementsMin = obj.optString("enc", "14"),
                    felicitationsMin = obj.optString("fel", "16"),
                    avertissementTravailMin = obj.optString("avMin", "7"),
                    avertissementTravailMaxExclu = obj.optString("avMax", "9"),
                    blameTravailMaxExclu = obj.optString("blMax", "7")
                )
            } catch (_: Exception) {
                SeuilsDistinctions()
            }
        }

        fun fromMap(map: Map<String, String>): SchoolSettings = SchoolSettings(
            ministere = map[ParamKeys.MINISTERE] ?: "Ministère des Enseignements Secondaire, Technique et de la Formation Professionnelle",
            pays = map[ParamKeys.PAYS] ?: "RÉPUBLIQUE DU BÉNIN",
            devise = map[ParamKeys.DEVISE] ?: "Fraternité - Justice - Travail",
            etablissement = map[ParamKeys.ETABLISSEMENT] ?: "CEG MoScolaire",
            adresse = map[ParamKeys.ADRESSE] ?: "B.P. 000 Cotonou, Bénin",
            telephone = map[ParamKeys.TELEPHONE] ?: "+229 01 00 00 00 00",
            directeur = map[ParamKeys.DIRECTEUR] ?: "",
            titreSignataire = map[ParamKeys.TITRE_SIGNATAIRE] ?: "Le Directeur",
            lieuBulletin = map[ParamKeys.LIEU_BULLETIN] ?: "Cotonou",
            bareme = map[ParamKeys.BAREME] ?: "20",
            moyennePassage = map[ParamKeys.MOYENNE_PASSAGE] ?: "10",
            theme = map[ParamKeys.THEME] ?: "clair",
            police = map[ParamKeys.POLICE] ?: "moderne",
            taillePolice = map[ParamKeys.TAILLE_POLICE] ?: "normale",
            derniereSauvegarde = map[ParamKeys.DERNIERE_SAUVEGARDE] ?: "",
            seuilsAppreciation = appreciationFromJson(map[ParamKeys.SEUILS_APPRECIATION]),
            seuilsDistinctions = distinctionsFromJson(map[ParamKeys.SEUILS_DISTINCTIONS])
        )
    }
}
