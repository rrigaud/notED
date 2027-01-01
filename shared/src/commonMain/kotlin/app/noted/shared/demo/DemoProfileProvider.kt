package app.noted.shared.demo

import app.noted.shared.NotEdConfig
import app.noted.shared.model.ApiEnvelope
import app.noted.shared.model.DisciplineDto
import app.noted.shared.model.EnsembleMatieresDto
import app.noted.shared.model.GradeDto
import app.noted.shared.model.HomeworkDay
import app.noted.shared.model.HomeworkDocument
import app.noted.shared.model.HomeworkEntry
import app.noted.shared.model.HomeworkPayload
import app.noted.shared.model.MailMessage
import app.noted.shared.model.MessageAttachment
import app.noted.shared.model.MessageFolder
import app.noted.shared.model.MessagesPayload
import app.noted.shared.model.NotesPayloadDto
import app.noted.shared.model.PeriodDto
import app.noted.shared.model.StudentSummary
import app.noted.shared.model.TimetablePayload
import app.noted.shared.model.TimetableSlot

/**
 * Profil fictif réaliste d'élève de collège (3 trimestres complets, 11 matières,
 * devoirs & contenus toute l'année, messagerie fournie, emploi du temps dynamique A/B)
 * pour le mode Démo et la validation App Store / Google Play.
 */
object DemoProfileProvider {
    val demoStudent = StudentSummary(
        id = 999001L,
        firstName = "Camille",
        lastName = "Martin",
        className = "4ème B",
        classCode = "4B",
        schoolName = "Collège Jules Verne (Démo)",
    )

    val demoSiblings = listOf(
        demoStudent,
        StudentSummary(
            id = 999002L,
            firstName = "Lucas",
            lastName = "Martin",
            className = "6ème A",
            classCode = "6A",
            schoolName = "Collège Jules Verne (Démo)",
        ),
    )

    private const val DEFAULT_TODAY_ISO = "2026-12-26"

    private fun rebaseSchoolYear(dateIso: String, schoolStartYear: Int): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        val year = parts[0].toIntOrNull() ?: return dateIso
        val offset = year - 2026
        val targetYear = schoolStartYear + offset
        return "${targetYear.toString().padStart(4, '0')}-${parts[1]}-${parts[2]}"
    }

    fun createNotesPayload(todayIso: String = DEFAULT_TODAY_ISO): NotesPayloadDto {
        val y0 = schoolYearStart(todayIso)
        val disciplines = listOf(
            DisciplineDto(id = 1, codeMatiere = "MATH", discipline = "Mathématiques", coef = 4.0),
            DisciplineDto(id = 2, codeMatiere = "FRAN", discipline = "Français", coef = 4.0),
            DisciplineDto(id = 3, codeMatiere = "ANGL", discipline = "Anglais LV1", coef = 3.0),
            DisciplineDto(id = 4, codeMatiere = "HIST", discipline = "Histoire-Géographie", coef = 3.0),
            DisciplineDto(id = 5, codeMatiere = "ESPA", discipline = "Espagnol LV2", coef = 2.0),
            DisciplineDto(id = 6, codeMatiere = "SVT", discipline = "Sciences de la vie et de la Terre", coef = 2.0),
            DisciplineDto(id = 7, codeMatiere = "PHYS", discipline = "Physique-Chimie", coef = 2.0),
            DisciplineDto(id = 8, codeMatiere = "TECH", discipline = "Technologie", coef = 1.5),
            DisciplineDto(id = 9, codeMatiere = "ARTS", discipline = "Arts plastiques", coef = 1.0),
            DisciplineDto(id = 10, codeMatiere = "MUSI", discipline = "Éducation musicale", coef = 1.0),
            DisciplineDto(id = 11, codeMatiere = "EPS", discipline = "Éducation physique et sportive", coef = 1.0),
        )

        val rawPeriods = listOf(
            PeriodDto(
                idPeriode = "A001",
                codePeriode = "A001",
                periode = "Trimestre 1",
                dateDebut = "2026-09-01",
                dateFin = "2026-11-30",
                ensembleMatieres = EnsembleMatieresDto(disciplines = disciplines),
            ),
            PeriodDto(
                idPeriode = "A002",
                codePeriode = "A002",
                periode = "Trimestre 2",
                dateDebut = "2026-12-01",
                dateFin = "2027-03-07",
                ensembleMatieres = EnsembleMatieresDto(disciplines = disciplines),
            ),
            PeriodDto(
                idPeriode = "A003",
                codePeriode = "A003",
                periode = "Trimestre 3",
                dateDebut = "2027-03-08",
                dateFin = "2027-06-30",
                ensembleMatieres = EnsembleMatieresDto(disciplines = disciplines),
            ),
        )
        val periods = rawPeriods.map {
            it.copy(
                dateDebut = rebaseSchoolYear(it.dateDebut, y0),
                dateFin = rebaseSchoolYear(it.dateFin, y0),
            )
        }

        val rawNotes = listOf(
            // ==================== TRIMESTRE 1 (27 notes) ====================
            GradeDto(id = 101, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Nombres relatifs", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "12,8", minClasse = "6,5", maxClasse = "19", date = "2026-09-18"),
            GradeDto(id = 102, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Interrogation calcul littéral", valeur = "8,5", noteSur = "10", coef = "1", moyenneClasse = "6,8", minClasse = "3,5", maxClasse = "10", date = "2026-10-09"),
            GradeDto(id = 103, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Contrôle Pythagore", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "7", maxClasse = "19,5", date = "2026-11-12"),
            GradeDto(id = 104, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Flash calcul mental", valeur = "4,5", noteSur = "5", coef = "0,5", moyenneClasse = "3,6", minClasse = "1,5", maxClasse = "5", date = "2026-11-24"),

            GradeDto(id = 105, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Dictée préparée", valeur = "13,5", noteSur = "20", coef = "1", moyenneClasse = "11,9", minClasse = "5", maxClasse = "18,5", date = "2026-09-24"),
            GradeDto(id = 106, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Rédaction fantastique", valeur = "14,5", noteSur = "20", coef = "2", moyenneClasse = "12,7", minClasse = "8", maxClasse = "18", date = "2026-10-20"),
            GradeDto(id = 107, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Lecture cursive", valeur = "Abs", noteSur = "20", coef = "1", moyenneClasse = "13,2", minClasse = "7", maxClasse = "18", date = "2026-11-10"),
            GradeDto(id = 108, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Grammaire — valeurs des temps", valeur = "15", noteSur = "20", coef = "1", moyenneClasse = "12,1", minClasse = "6", maxClasse = "18,5", date = "2026-11-21"),

            GradeDto(id = 109, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Compréhension orale", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,1", minClasse = "8,5", maxClasse = "19", date = "2026-09-29"),
            GradeDto(id = 110, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Vocabulaire — city life", valeur = "9", noteSur = "10", coef = "0,5", moyenneClasse = "7,4", minClasse = "4", maxClasse = "10", date = "2026-10-16"),
            GradeDto(id = 111, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Expression écrite", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "13,4", minClasse = "7,5", maxClasse = "18,5", date = "2026-11-05"),

            GradeDto(id = 112, codePeriode = "A001", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Les Lumières", valeur = "14", noteSur = "20", coef = "2", moyenneClasse = "12,2", minClasse = "6", maxClasse = "18", date = "2026-10-04"),
            GradeDto(id = 113, codePeriode = "A001", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Croquis métropoles", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "13,6", minClasse = "8", maxClasse = "19", date = "2026-11-16"),
            GradeDto(id = 114, codePeriode = "A001", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Repères chronologiques", valeur = "8", noteSur = "10", coef = "0,5", moyenneClasse = "6,9", minClasse = "3", maxClasse = "9,5", date = "2026-11-26"),

            GradeDto(id = 115, codePeriode = "A001", codeMatiere = "ESPA", libelleMatiere = "Espagnol LV2", devoir = "Presentaciones", valeur = "16,5", noteSur = "20", coef = "1", moyenneClasse = "13,8", minClasse = "8", maxClasse = "19", date = "2026-10-07"),
            GradeDto(id = 116, codePeriode = "A001", codeMatiere = "ESPA", libelleMatiere = "Espagnol LV2", devoir = "Verbes irréguliers au présent", valeur = "14", noteSur = "20", coef = "1,5", moyenneClasse = "12,4", minClasse = "6,5", maxClasse = "18,5", date = "2026-11-19"),

            GradeDto(id = 117, codePeriode = "A001", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Séismes et volcans", valeur = "15", noteSur = "20", coef = "2", moyenneClasse = "12,9", minClasse = "7", maxClasse = "18,5", date = "2026-10-14"),
            GradeDto(id = 118, codePeriode = "A001", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Schéma tectonique", valeur = "16,5", noteSur = "20", coef = "1", moyenneClasse = "13,7", minClasse = "8,5", maxClasse = "19", date = "2026-11-23"),

            GradeDto(id = 119, codePeriode = "A001", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "TP mélanges", valeur = "17,5", noteSur = "20", coef = "1", moyenneClasse = "14,2", minClasse = "9", maxClasse = "19", date = "2026-10-02"),
            GradeDto(id = 120, codePeriode = "A001", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "Évaluation air & masse", valeur = "13,5", noteSur = "20", coef = "2", moyenneClasse = "11,8", minClasse = "6", maxClasse = "17,5", date = "2026-11-18"),

            GradeDto(id = 121, codePeriode = "A001", codeMatiere = "TECH", libelleMatiere = "Technologie", devoir = "Chaîne d'information", valeur = "15,5", noteSur = "20", coef = "1", moyenneClasse = "13,3", minClasse = "8", maxClasse = "18,5", date = "2026-10-13"),
            GradeDto(id = 122, codePeriode = "A001", codeMatiere = "TECH", libelleMatiere = "Technologie", devoir = "Algorithme Scratch", valeur = "17", noteSur = "20", coef = "2", moyenneClasse = "14,0", minClasse = "9", maxClasse = "19,5", date = "2026-11-20"),

            GradeDto(id = 123, codePeriode = "A001", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Perspective atmosphérique", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "14,5", minClasse = "10", maxClasse = "19", date = "2026-10-19"),
            GradeDto(id = 124, codePeriode = "A001", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Détournement d'objet", valeur = "14,5", noteSur = "20", coef = "1", moyenneClasse = "13,9", minClasse = "9,5", maxClasse = "18,5", date = "2026-11-25"),

            GradeDto(id = 125, codePeriode = "A001", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Chant collectif", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,8", minClasse = "11", maxClasse = "19", date = "2026-10-21"),
            GradeDto(id = 126, codePeriode = "A001", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Écoute comparée", valeur = "15", noteSur = "20", coef = "1", moyenneClasse = "13,4", minClasse = "8,5", maxClasse = "18,5", date = "2026-11-27"),

            GradeDto(id = 127, codePeriode = "A001", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Demi-fond", valeur = "16,5", noteSur = "20", coef = "1", moyenneClasse = "14,0", minClasse = "9,5", maxClasse = "19,5", date = "2026-11-08"),

            // ==================== TRIMESTRE 2 (26 notes) ====================
            GradeDto(id = 201, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Fractions", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "12,5", minClasse = "6", maxClasse = "19,5", date = "2026-12-14"),
            GradeDto(id = 202, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Puissances de 10", valeur = "17", noteSur = "20", coef = "2", moyenneClasse = "13,0", minClasse = "7", maxClasse = "20", date = "2027-01-22"),
            GradeDto(id = 203, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Proportionnalité — vitesse", valeur = "15", noteSur = "20", coef = "1,5", moyenneClasse = "12,2", minClasse = "6,5", maxClasse = "19", date = "2027-02-16"),
            GradeDto(id = 204, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Interro rapide fractions", valeur = "4", noteSur = "5", coef = "0,5", moyenneClasse = "3,3", minClasse = "1", maxClasse = "5", date = "2026-12-21"),

            GradeDto(id = 205, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Commentaire poésie", valeur = "15", noteSur = "20", coef = "2", moyenneClasse = "12,9", minClasse = "7,5", maxClasse = "18,5", date = "2027-01-12"),
            GradeDto(id = 206, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Devoir non significatif", valeur = "10", noteSur = "20", coef = "1", nonSignificatif = true, moyenneClasse = "11,5", minClasse = "5", maxClasse = "17", date = "2027-01-28"),
            GradeDto(id = 207, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Dictée bilan", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "12,4", minClasse = "6", maxClasse = "19", date = "2027-02-19"),

            GradeDto(id = 208, codePeriode = "A002", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Exposé oral", valeur = "18", noteSur = "20", coef = "1", moyenneClasse = "14,8", minClasse = "10", maxClasse = "19,5", date = "2027-01-18"),
            GradeDto(id = 209, codePeriode = "A002", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Prétérit simple & continu", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,2", minClasse = "7,5", maxClasse = "19", date = "2027-02-09"),
            GradeDto(id = 210, codePeriode = "A002", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Compréhension écrite", valeur = "8,5", noteSur = "10", coef = "1", moyenneClasse = "7,1", minClasse = "4", maxClasse = "9,5", date = "2027-02-25"),

            GradeDto(id = 211, codePeriode = "A002", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Révolution française", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "12,8", minClasse = "6,5", maxClasse = "18,5", date = "2027-01-25"),
            GradeDto(id = 212, codePeriode = "A002", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Le tourisme mondial", valeur = "14", noteSur = "20", coef = "1", moyenneClasse = "12,9", minClasse = "7", maxClasse = "18", date = "2027-02-18"),

            GradeDto(id = 213, codePeriode = "A002", codeMatiere = "ESPA", libelleMatiere = "Espagnol LV2", devoir = "Dialogue au restaurant", valeur = "17,5", noteSur = "20", coef = "1", moyenneClasse = "14,2", minClasse = "9", maxClasse = "19", date = "2027-01-19"),
            GradeDto(id = 214, codePeriode = "A002", codeMatiere = "ESPA", libelleMatiere = "Espagnol LV2", devoir = "Évaluation mi-trimestre", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "12,7", minClasse = "7", maxClasse = "18,5", date = "2027-02-23"),

            GradeDto(id = 215, codePeriode = "A002", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Système nerveux", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,2", minClasse = "7", maxClasse = "19", date = "2027-02-05"),
            GradeDto(id = 216, codePeriode = "A002", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "TP observation microscope", valeur = "18", noteSur = "20", coef = "1", moyenneClasse = "14,9", minClasse = "10", maxClasse = "19,5", date = "2026-12-16"),

            GradeDto(id = 217, codePeriode = "A002", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "Circuits électriques", valeur = "15", noteSur = "20", coef = "2", moyenneClasse = "12,6", minClasse = "6", maxClasse = "18,5", date = "2027-02-11"),
            GradeDto(id = 218, codePeriode = "A002", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "Loi d'Ohm — mesures", valeur = "16,5", noteSur = "20", coef = "1", moyenneClasse = "13,4", minClasse = "8", maxClasse = "19", date = "2027-03-01"),

            GradeDto(id = 219, codePeriode = "A002", codeMatiere = "TECH", libelleMatiere = "Technologie", devoir = "Modélisation 3D", valeur = "16,5", noteSur = "20", coef = "1,5", moyenneClasse = "14,1", minClasse = "8,5", maxClasse = "19", date = "2027-01-20"),
            GradeDto(id = 220, codePeriode = "A002", codeMatiere = "TECH", libelleMatiere = "Technologie", devoir = "Cahier des charges robot", valeur = "15", noteSur = "20", coef = "1", moyenneClasse = "13,2", minClasse = "8", maxClasse = "18", date = "2027-02-24"),

            GradeDto(id = 221, codePeriode = "A002", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Autoportrait expressif", valeur = "17,5", noteSur = "20", coef = "1", moyenneClasse = "14,6", minClasse = "10", maxClasse = "19,5", date = "2027-01-26"),
            GradeDto(id = 222, codePeriode = "A002", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Lumière & contrastes", valeur = "15", noteSur = "20", coef = "1", moyenneClasse = "13,8", minClasse = "9", maxClasse = "18,5", date = "2027-02-22"),

            GradeDto(id = 223, codePeriode = "A002", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Rythmes polyphoniques", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "14,1", minClasse = "9,5", maxClasse = "19", date = "2027-02-02"),
            GradeDto(id = 224, codePeriode = "A002", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Histoire du jazz", valeur = "17,5", noteSur = "20", coef = "1", moyenneClasse = "14,5", minClasse = "10", maxClasse = "19", date = "2027-02-26"),

            GradeDto(id = 225, codePeriode = "A002", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Badminton", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,4", minClasse = "10", maxClasse = "19", date = "2027-02-19"),
            GradeDto(id = 226, codePeriode = "A002", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Natation — parcours", valeur = "Disp", noteSur = "20", coef = "1", moyenneClasse = "13,9", minClasse = "9", maxClasse = "19", date = "2027-03-02"),

            // ==================== TRIMESTRE 3 (20 notes) ====================
            GradeDto(id = 301, codePeriode = "A003", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Statistiques", valeur = "18", noteSur = "20", coef = "2", moyenneClasse = "13,7", minClasse = "8", maxClasse = "20", date = "2027-04-02"),
            GradeDto(id = 302, codePeriode = "A003", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Équations du 1er degré", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "12,9", minClasse = "6,5", maxClasse = "19,5", date = "2027-05-14"),
            GradeDto(id = 303, codePeriode = "A003", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Probabilités — TP tableur", valeur = "9,5", noteSur = "10", coef = "1", moyenneClasse = "7,6", minClasse = "4,5", maxClasse = "10", date = "2027-06-03"),

            GradeDto(id = 304, codePeriode = "A003", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Théâtre — analyse de scène", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "8", maxClasse = "19", date = "2027-04-15"),
            GradeDto(id = 305, codePeriode = "A003", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Dissertation courte", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "12,6", minClasse = "7", maxClasse = "18,5", date = "2027-05-24"),

            GradeDto(id = 306, codePeriode = "A003", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Contrôle final", valeur = "17,5", noteSur = "20", coef = "2", moyenneClasse = "14,3", minClasse = "9", maxClasse = "19,5", date = "2027-05-06"),
            GradeDto(id = 307, codePeriode = "A003", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Podcast — projet final", valeur = "18,5", noteSur = "20", coef = "1,5", moyenneClasse = "15,1", minClasse = "10,5", maxClasse = "20", date = "2027-06-02"),

            GradeDto(id = 308, codePeriode = "A003", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Mondialisation", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "13,5", minClasse = "7,5", maxClasse = "19", date = "2027-05-12"),
            GradeDto(id = 309, codePeriode = "A003", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Croquis espaces productifs", valeur = "15", noteSur = "20", coef = "1", moyenneClasse = "12,8", minClasse = "7", maxClasse = "18,5", date = "2027-06-04"),

            GradeDto(id = 310, codePeriode = "A003", codeMatiere = "ESPA", libelleMatiere = "Espagnol LV2", devoir = "Compréhension audio", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,0", minClasse = "9", maxClasse = "19", date = "2027-04-28"),
            GradeDto(id = 311, codePeriode = "A003", codeMatiere = "ESPA", libelleMatiere = "Espagnol LV2", devoir = "Exposé — ville d'Espagne", valeur = "18", noteSur = "20", coef = "1,5", moyenneClasse = "14,7", minClasse = "10", maxClasse = "19,5", date = "2027-05-27"),

            GradeDto(id = 312, codePeriode = "A003", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Reproduction & santé", valeur = "17", noteSur = "20", coef = "2", moyenneClasse = "13,8", minClasse = "8,5", maxClasse = "19", date = "2027-05-18"),
            GradeDto(id = 313, codePeriode = "A003", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Bilan biodiversité", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "13,3", minClasse = "8", maxClasse = "18,5", date = "2027-06-08"),

            GradeDto(id = 314, codePeriode = "A003", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "Lumière & vitesse", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "7", maxClasse = "19", date = "2027-05-21"),
            GradeDto(id = 315, codePeriode = "A003", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "TP réfraction", valeur = "17,5", noteSur = "20", coef = "1", moyenneClasse = "14,4", minClasse = "9,5", maxClasse = "19,5", date = "2027-06-09"),

            GradeDto(id = 316, codePeriode = "A003", codeMatiere = "TECH", libelleMatiere = "Technologie", devoir = "Dossier projet annuel", valeur = "17,5", noteSur = "20", coef = "2", moyenneClasse = "14,5", minClasse = "9,5", maxClasse = "19,5", date = "2027-05-28"),
            GradeDto(id = 317, codePeriode = "A003", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Installation en volume", valeur = "18", noteSur = "20", coef = "1", moyenneClasse = "15,2", minClasse = "11", maxClasse = "20", date = "2027-05-19"),
            GradeDto(id = 318, codePeriode = "A003", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Création bande-son", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,7", minClasse = "10,5", maxClasse = "19", date = "2027-05-26"),
            GradeDto(id = 319, codePeriode = "A003", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Acrosport", valeur = "18", noteSur = "20", coef = "1", moyenneClasse = "14,9", minClasse = "10,5", maxClasse = "19,5", date = "2027-05-25"),
            GradeDto(id = 320, codePeriode = "A003", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Relais vitesse", valeur = "16,5", noteSur = "20", coef = "1", moyenneClasse = "13,9", minClasse = "9,5", maxClasse = "19", date = "2027-06-10"),
        )

        val notes = rawNotes.map {
            it.copy(date = rebaseSchoolYear(it.date, y0))
        }
        return NotesPayloadDto(periodes = periods, notes = notes)
    }

    fun createRawEnvelopeJson(todayIso: String = DEFAULT_TODAY_ISO): String {
        val envelope = ApiEnvelope(
            code = 200,
            token = "",
            message = "",
            data = createNotesPayload(todayIso = todayIso),
        )
        return NotEdConfig.prettyJson.encodeToString(
            ApiEnvelope.serializer(NotesPayloadDto.serializer()),
            envelope,
        )
    }

    fun createHomeworkPayload(todayIso: String = DEFAULT_TODAY_ISO): HomeworkPayload {
        // Dates passées (séances de cours pour l'onglet Contenu)
        val past4 = shiftSchoolDays(todayIso, -5)
        val past3 = shiftSchoolDays(todayIso, -3)
        val past2 = shiftSchoolDays(todayIso, -2)
        val past1 = shiftSchoolDays(todayIso, -1)
        // Dates à venir (toujours en jours de cours Lun..Ven à partir de demain)
        val due1 = shiftSchoolDays(todayIso, 1)
        val due2 = shiftSchoolDays(todayIso, 2)
        val due3 = shiftSchoolDays(todayIso, 3)
        val due4 = shiftSchoolDays(todayIso, 4)
        val due5 = shiftSchoolDays(todayIso, 5)
        val due6 = shiftSchoolDays(todayIso, 7)
        val due7 = shiftSchoolDays(todayIso, 10)
        val due8 = shiftSchoolDays(todayIso, 14)
        val due9 = shiftSchoolDays(todayIso, 21)
        val due10 = shiftSchoolDays(todayIso, 32)
        val due11 = shiftSchoolDays(todayIso, 45)

        val days = listOf(
            // Séances passées riches pour l'onglet Contenu
            HomeworkDay(
                date = past4,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-ct-0a",
                        date = past4,
                        subjectCode = "FRAN",
                        subjectName = "Français",
                        teacherName = "M. Lefèvre",
                        homeworkId = 0L,
                        sessionText = "Lecture analytique d'une scène d'exposition et relevé des procédés dramatiques.",
                        hasHomework = false,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = past3,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-ct-0b",
                        date = past3,
                        subjectCode = "PHYS",
                        subjectName = "Physique-Chimie",
                        teacherName = "M. Petit",
                        homeworkId = 0L,
                        sessionText = "Activité expérimentale : mesure de tension dans un circuit en série et en dérivation.",
                        hasHomework = false,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = past2,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-ct-1",
                        date = past2,
                        subjectCode = "SVT",
                        subjectName = "Sciences de la vie et de la Terre",
                        teacherName = "M. Moreau",
                        homeworkId = 0L,
                        sessionText = "TP microscope : observation de cellules nerveuses et réalisation d'un croquis légendé.",
                        hasHomework = false,
                        hasSessionContent = true,
                    ),
                    HomeworkEntry(
                        id = "demo-ct-2",
                        date = past2,
                        subjectCode = "TECH",
                        subjectName = "Technologie",
                        teacherName = "M. Girard",
                        homeworkId = 0L,
                        sessionText = "Découverte de la modélisation 3D : création d'un support de capteur.",
                        hasHomework = false,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = past1,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-ct-3",
                        date = past1,
                        subjectCode = "MATH",
                        subjectName = "Mathématiques",
                        teacherName = "Mme Martin",
                        homeworkId = 0L,
                        sessionText = "Correction du contrôle sur les fractions et synthèse des règles de simplification.",
                        hasHomework = false,
                        hasSessionContent = true,
                    ),
                    HomeworkEntry(
                        id = "demo-ct-4",
                        date = past1,
                        subjectCode = "ESPA",
                        subjectName = "Espagnol LV2",
                        teacherName = "Sra Ruiz",
                        homeworkId = 0L,
                        sessionText = "Compréhension orale : las fiestas de invierno en España. Vocabulaire noté dans le cahier.",
                        hasHomework = false,
                        hasSessionContent = true,
                    ),
                ),
            ),
            // Prochains jours de cours (timeline Accueil E1 + Devoirs)
            HomeworkDay(
                date = due1,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-1",
                        date = due1,
                        subjectCode = "MATH",
                        subjectName = "Mathématiques",
                        teacherName = "Mme Martin",
                        homeworkId = 9001L,
                        assignedDate = shiftSchoolDays(due1, -4),
                        homeworkText = "Exercices 14, 15 et 18 page 124 (fractions et simplification).\nPenser à apporter la calculatrice.",
                        isDone = false,
                        isEvaluation = false,
                        homeworkDocuments = listOf(
                            HomeworkDocument(id = 1L, libelle = "Fiche_fractions.pdf", type = "FICHIER_CDT", taille = 184200L),
                        ),
                        sessionText = "Chapitre 5 : addition et soustraction de fractions.\nCorrection des exercices 9 et 10 au tableau.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                    HomeworkEntry(
                        id = "demo-hw-2",
                        date = due1,
                        subjectCode = "FRAN",
                        subjectName = "Français",
                        teacherName = "M. Lefèvre",
                        homeworkId = 9002L,
                        assignedDate = shiftSchoolDays(due1, -5),
                        homeworkText = "Relire l'acte I de la pièce et préparer les 3 questions distribuées en classe.",
                        isDone = true,
                        isEvaluation = false,
                        sessionText = "Étude du portrait moral du personnage principal et relevé des champs lexicaux.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                    HomeworkEntry(
                        id = "demo-hw-3",
                        date = due1,
                        subjectCode = "EPS",
                        subjectName = "Éducation physique et sportive",
                        teacherName = "M. Durand",
                        homeworkId = 9003L,
                        assignedDate = shiftSchoolDays(due1, -4),
                        homeworkText = "Apporter la tenue de sport et les chaussures propres pour le cycle badminton.",
                        isDone = true,
                        isEvaluation = false,
                        sessionText = "Tournoi par poules : mise en place de l'arbitrage.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due2,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-4",
                        date = due2,
                        subjectCode = "HIST",
                        subjectName = "Histoire-Géographie",
                        teacherName = "Mme Bernard",
                        homeworkId = 9004L,
                        assignedDate = shiftSchoolDays(due2, -5),
                        homeworkText = "Évaluation sur la Révolution française (dates clés, définitions et étude de document).",
                        isDone = false,
                        isEvaluation = true,
                        sessionText = "Bilan du chapitre et méthode pour analyser un texte historique.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                    HomeworkEntry(
                        id = "demo-hw-5",
                        date = due2,
                        subjectCode = "ANGL",
                        subjectName = "Anglais LV1",
                        teacherName = "Mrs Smith",
                        homeworkId = 9005L,
                        assignedDate = shiftSchoolDays(due2, -4),
                        homeworkText = "Apprendre le vocabulaire p. 42 et rédiger 5 phrases au prétérit.",
                        isDone = false,
                        isEvaluation = false,
                        sessionText = "Compréhension orale : London trip. Révision des verbes irréguliers.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due3,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-6",
                        date = due3,
                        subjectCode = "PHYS",
                        subjectName = "Physique-Chimie",
                        teacherName = "M. Petit",
                        homeworkId = 9006L,
                        assignedDate = shiftSchoolDays(due3, -4),
                        homeworkText = "Schématiser le montage série / dérivation vu en TP et répondre aux questions 1 et 2.",
                        isDone = true,
                        isEvaluation = false,
                        sessionText = "Introduction aux circuits électriques et mesure d'intensité.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due4,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-7",
                        date = due4,
                        subjectCode = "SVT",
                        subjectName = "Sciences de la vie et de la Terre",
                        teacherName = "M. Moreau",
                        homeworkId = 9007L,
                        assignedDate = shiftSchoolDays(due4, -5),
                        homeworkText = "Terminer la légende du schéma du système nerveux et coller la fiche dans le cahier.",
                        isDone = false,
                        isEvaluation = false,
                        sessionText = "Observation microscopique et construction du bilan sur le message nerveux.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                    HomeworkEntry(
                        id = "demo-hw-8",
                        date = due4,
                        subjectCode = "ESPA",
                        subjectName = "Espagnol LV2",
                        teacherName = "Sra Ruiz",
                        homeworkId = 9008L,
                        assignedDate = shiftSchoolDays(due4, -4),
                        homeworkText = "Contrôle de verbes : réviser ser, estar, ir, tener et hacer au présent.",
                        isDone = false,
                        isEvaluation = true,
                        sessionText = "Entraînement oral en binôme sur les dialogues au restaurant.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due5,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-9",
                        date = due5,
                        subjectCode = "ARTS",
                        subjectName = "Arts plastiques",
                        teacherName = "Mme Laurent",
                        homeworkId = 9009L,
                        assignedDate = shiftSchoolDays(due5, -5),
                        homeworkText = "Apporter deux crayons gras (2B / 4B) et une image de portrait pour le projet lumière.",
                        isDone = false,
                        isEvaluation = false,
                        sessionText = "Présentation du sujet : autoportrait expressif et contrastes.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            // Suite (toujours peuplée !)
            HomeworkDay(
                date = due6,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-10",
                        date = due6,
                        subjectCode = "ANGL",
                        subjectName = "Anglais LV1",
                        teacherName = "Mrs Smith",
                        homeworkId = 9010L,
                        assignedDate = shiftSchoolDays(due6, -4),
                        homeworkText = "Interrogation orale : préparer sa fiche mots-clés pour le passage en classe.",
                        isDone = false,
                        isEvaluation = true,
                        sessionText = "Atelier prononciation et intonation pour l'exposé.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due7,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-11",
                        date = due7,
                        subjectCode = "MATH",
                        subjectName = "Mathématiques",
                        teacherName = "Mme Martin",
                        homeworkId = 9011L,
                        assignedDate = shiftSchoolDays(due7, -5),
                        homeworkText = "DM n°4 sur les puissances de 10 (exercices 1 à 4 de la feuille distribuée).",
                        isDone = false,
                        isEvaluation = false,
                        homeworkDocuments = listOf(
                            HomeworkDocument(id = 2L, libelle = "DM4_puissances.pdf", type = "FICHIER_CDT", taille = 142800L),
                        ),
                        sessionText = "Notation scientifique et ordres de grandeur.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due8,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-12",
                        date = due8,
                        subjectCode = "TECH",
                        subjectName = "Technologie",
                        teacherName = "M. Girard",
                        homeworkId = 9012L,
                        assignedDate = shiftSchoolDays(due8, -5),
                        homeworkText = "Finaliser le croquis coté du châssis du robot en binôme.",
                        isDone = false,
                        isEvaluation = false,
                        sessionText = "Cahier des charges fonctionnel et contraintes mécaniques.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due9,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-13",
                        date = due9,
                        subjectCode = "SVT",
                        subjectName = "Sciences de la vie et de la Terre",
                        teacherName = "M. Moreau",
                        homeworkId = 9013L,
                        assignedDate = shiftSchoolDays(due9, -7),
                        homeworkText = "Contrôle bilan : le système nerveux et les organes sensoriels.",
                        isDone = false,
                        isEvaluation = true,
                        sessionText = "Révisions guidées et quiz de préparation.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due10,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-14",
                        date = due10,
                        subjectCode = "FRAN",
                        subjectName = "Français",
                        teacherName = "M. Lefèvre",
                        homeworkId = 9014L,
                        assignedDate = shiftSchoolDays(due10, -8),
                        homeworkText = "Lire les 20 premières pages de la pièce de théâtre et résumer la situation initiale.",
                        isDone = false,
                        isEvaluation = false,
                        sessionText = "Ouverture de la séquence théâtre du XVIIe siècle.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
            HomeworkDay(
                date = due11,
                entries = listOf(
                    HomeworkEntry(
                        id = "demo-hw-15",
                        date = due11,
                        subjectCode = "ANGL",
                        subjectName = "Anglais LV1",
                        teacherName = "Mrs Smith",
                        homeworkId = 9015L,
                        assignedDate = shiftSchoolDays(due11, -9),
                        homeworkText = "Évaluation finale de compréhension écrite et d'expression.",
                        isDone = false,
                        isEvaluation = true,
                        sessionText = "Révisions des temps et méthodologie de rédaction.",
                        hasHomework = true,
                        hasSessionContent = true,
                    ),
                ),
            ),
        )

        return HomeworkPayload(
            days = days,
            availableDates = days.map { it.date },
            rawDetailKeys = emptyList(),
        )
    }

    fun createMessagesPayload(
        folderType: String = "received",
        folderId: Long = 0L,
        todayIso: String = DEFAULT_TODAY_ISO,
    ): MessagesPayload {
        fun msgDate(daysAgo: Int, time: String): String = "${addDaysIso(todayIso, -daysAgo)} $time"

        val folders = listOf(
            MessageFolder(id = 101L, name = "Sorties scolaires"),
            MessageFolder(id = 102L, name = "Administratif"),
            MessageFolder(id = 103L, name = "Association sportive"),
        )
        val received = listOf(
            MailMessage(
                id = 5001L,
                subject = "Préparation du contrôle sur les fractions",
                date = msgDate(1, "17:42:00"),
                isRead = false,
                senderName = "Mme Martin",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nPour préparer au mieux l'évaluation à venir sur les fractions, vous trouverez en pièce jointe une fiche de révision facultative avec la correction au dos.\n\nBon courage,\nMme Martin",
                attachments = listOf(
                    MessageAttachment(id = 1L, libelle = "Fiche_revision_fractions.pdf", type = "FICHIER_CDT", taille = 245000L),
                ),
            ),
            MailMessage(
                id = 5002L,
                subject = "Rappel : sortie au musée",
                date = msgDate(3, "09:15:00"),
                isRead = false,
                senderName = "Mme Bernard",
                senderRole = "P",
                folderType = "received",
                folderId = 101L,
                contentText = "Bonjour à tous,\n\nNous vous rappelons la sortie au musée prévue prochainement. Départ devant le collège à 8h30 et retour vers 16h15.\n\nMerci de penser au pique-nique et de rapporter l'autorisation parentale signée.\n\nCordialement,\nMme Bernard",
                attachments = listOf(
                    MessageAttachment(id = 2L, libelle = "Autorisation_parentale.pdf", type = "FICHIER_CDT", taille = 118000L),
                    MessageAttachment(id = 3L, libelle = "Programme_journee.pdf", type = "FICHIER_CDT", taille = 92000L),
                ),
            ),
            MailMessage(
                id = 5003L,
                subject = "Re : Lecture cursive et choix du roman",
                date = msgDate(5, "14:22:00"),
                isRead = false,
                senderName = "M. Lefèvre",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nParfait, ce choix est tout à fait adapté ! Bonnes lectures à Camille.\n\nBien cordialement,\nM. Lefèvre\n\nDe Parent Martin\n(le jeudi 17 décembre 2026 à 18:10)\nBonjour monsieur, est-il possible de choisir un titre de la liste secondaire disponible à la bibliothèque municipale ?\n\nDe M. Lefèvre\n(le mercredi 16 décembre 2026 à 17:52)\nBonjour, chaque élève devra avoir choisi un roman parmi la liste distribuée en classe (disponible également au CDI).",
            ),
            MailMessage(
                id = 5004L,
                subject = "Absence signalée",
                date = msgDate(7, "14:05:00"),
                isRead = true,
                senderName = "Vie scolaire",
                senderRole = "A",
                senderFunction = "CPE",
                folderType = "received",
                folderId = 102L,
                contentText = "Bonjour,\n\nL'élève a été noté absent de 10h à 12h.\nMerci de bien vouloir justifier cette absence via EcoleDirecte ou le carnet de correspondance.\n\nLa vie scolaire",
            ),
            MailMessage(
                id = 5005L,
                subject = "Oral d'anglais – consignes et créneaux",
                date = msgDate(10, "16:30:00"),
                isRead = true,
                senderName = "Mrs Smith",
                senderRole = "P",
                folderType = "received",
                contentText = "Hello!\n\nLes passages à l'oral auront lieu sur deux séances prochainement. Pensez à préparer une fiche avec vos mots-clés uniquement (pas de texte rédigé).\n\nMrs Smith",
            ),
            MailMessage(
                id = 5006L,
                subject = "Informations et calendrier des conseils",
                date = msgDate(14, "11:20:00"),
                isRead = true,
                senderName = "Direction du collège",
                senderRole = "A",
                senderFunction = "Principale",
                folderType = "received",
                folderId = 102L,
                contentText = "Chères familles,\n\nVous trouverez ci-joint le calendrier des événements du trimestre ainsi que les dates des conseils de classe.\n\nBien cordialement,\nLa direction",
                attachments = listOf(
                    MessageAttachment(id = 4L, libelle = "Calendrier_trimestre.pdf", type = "FICHIER_CDT", taille = 156000L),
                ),
            ),
            MailMessage(
                id = 5007L,
                subject = "Compétition UNSS Badminton — mercredi",
                date = msgDate(20, "17:10:00"),
                isRead = true,
                senderName = "M. Durand",
                senderRole = "P",
                folderType = "received",
                folderId = 103L,
                contentText = "Bonjour,\n\nLa rencontre inter-collèges de badminton aura lieu mercredi après-midi au gymnase municipal. Pensez à la raquette, la gourde et l'autorisation de sortie.\n\nSportivement,\nM. Durand",
            ),
            MailMessage(
                id = 5008L,
                subject = "Matériel d'arts plastiques",
                date = msgDate(26, "15:40:00"),
                isRead = true,
                senderName = "Mme Laurent",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nPour la nouvelle séquence sur l'autoportrait, merci de prévoir deux crayons gras (2B et 4B) ainsi qu'une gomme mie de pain.\n\nMme Laurent",
            ),
            MailMessage(
                id = 5009L,
                subject = "Vaccination & suivi infirmerie",
                date = msgDate(34, "10:15:00"),
                isRead = true,
                senderName = "Infirmerie",
                senderRole = "A",
                senderFunction = "Infirmière scolaire",
                folderType = "received",
                folderId = 102L,
                contentText = "Bonjour,\n\nVous trouverez ci-joint la notice d'information concernant la visite médicale de routine organisée au collège.\n\nL'infirmière scolaire",
                attachments = listOf(
                    MessageAttachment(id = 5L, libelle = "Notice_infirmerie.pdf", type = "FICHIER_CDT", taille = 98000L),
                ),
            ),
            MailMessage(
                id = 5010L,
                subject = "Semaine de la presse au CDI",
                date = msgDate(41, "09:30:00"),
                isRead = true,
                senderName = "CDI",
                senderRole = "A",
                senderFunction = "Prof. documentaliste",
                folderType = "received",
                contentText = "Bonjour à tous,\n\nLe CDI organise une exposition et un atelier radio la semaine prochaine. Les inscriptions sont ouvertes sur la pause méridienne.\n\nÀ bientôt au CDI !",
            ),
            MailMessage(
                id = 5011L,
                subject = "TP circuits électriques — blouses",
                date = msgDate(54, "16:45:00"),
                isRead = true,
                senderName = "M. Petit",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nPensez à apporter votre blouse en coton à chaque séance de laboratoire pour des raisons de sécurité.\n\nM. Petit",
            ),
            MailMessage(
                id = 5012L,
                subject = "Échange épistolaire avec Madrid",
                date = msgDate(68, "18:05:00"),
                isRead = true,
                senderName = "Sra Ruiz",
                senderRole = "P",
                folderType = "received",
                folderId = 101L,
                contentText = "¡Hola a todos!\n\nNous démarrons un échange de lettres avec un collège partenaire à Madrid. Les élèves ont tiré au sort leur correspondant cette semaine.\n\nSra Ruiz",
            ),
            MailMessage(
                id = 5013L,
                subject = "Club chorale — répétition générale",
                date = msgDate(82, "12:15:00"),
                isRead = true,
                senderName = "Mme Claire",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nLa répétition hebdomadaire de la chorale aura lieu le jeudi de 12h45 à 13h30 en salle de musique.\n\nMme Claire",
            ),
            MailMessage(
                id = 5014L,
                subject = "Bienvenue en classe de 4ème B !",
                date = msgDate(104, "17:00:00"),
                isRead = true,
                senderName = "Mme Martin",
                senderRole = "P",
                folderType = "received",
                contentText = "Chers parents, chers élèves,\n\nJe suis ravie d'être la professeure principale de la 4ème B cette année. N'hésitez pas à me contacter via la messagerie pour toute question.\n\nTrès bonne année à tous,\nMme Martin",
            ),
        )
        val sent = listOf(
            MailMessage(
                id = 6001L,
                subject = "Justificatif d'absence",
                date = msgDate(6, "18:50:00"),
                isRead = true,
                senderName = "Vie scolaire",
                senderRole = "A",
                folderType = "sent",
                contentText = "Bonjour,\n\nVeuillez excuser l'absence de Camille ce matin pour un rendez-vous médical.\n\nCordialement,",
            ),
            MailMessage(
                id = 6002L,
                subject = "Lecture cursive et choix du roman",
                date = msgDate(8, "18:10:00"),
                isRead = true,
                senderName = "M. Lefèvre",
                senderRole = "P",
                folderType = "sent",
                contentText = "Bonjour monsieur,\n\nEst-il possible de choisir un titre de la liste secondaire disponible à la bibliothèque municipale ?\n\nMerci d'avance,",
            ),
            MailMessage(
                id = 6003L,
                subject = "Question autorisation sortie musée",
                date = msgDate(16, "20:05:00"),
                isRead = true,
                senderName = "Mme Bernard",
                senderRole = "P",
                folderType = "sent",
                contentText = "Bonsoir,\n\nNous vous remettons l'autorisation signée dès demain matin dans le carnet.\n\nCordialement,",
            ),
        )
        val drafts = listOf(
            MailMessage(
                id = 6501L,
                subject = "Dispense piscine — certificat médical",
                date = msgDate(2, "19:15:00"),
                isRead = true,
                senderName = "M. Durand",
                senderRole = "P",
                folderType = "draft",
                contentText = "Bonjour,\n\nJe vous transmettrai le certificat médical de reprise…",
            ),
        )
        val archived = listOf(
            MailMessage(
                id = 7001L,
                subject = "Réunion parents-professeurs",
                date = msgDate(44, "08:40:00"),
                isRead = true,
                senderName = "M. Moreau",
                senderRole = "P",
                folderType = "archived",
                contentText = "Bonjour,\n\nLes créneaux de la réunion parents-professeurs sont désormais disponibles. N'hésitez pas à me contacter si besoin.\n\nM. Moreau",
            ),
            MailMessage(
                id = 7002L,
                subject = "Distribution des manuels scolaires",
                date = msgDate(106, "16:20:00"),
                isRead = true,
                senderName = "Intendance",
                senderRole = "A",
                senderFunction = "Gestionnaire",
                folderType = "archived",
                contentText = "Bonjour,\n\nLes manuels scolaires sont distribués cette semaine. Merci de les couvrir rapidement.",
            ),
            MailMessage(
                id = 7003L,
                subject = "Photos de classe — bon de commande",
                date = msgDate(74, "14:10:00"),
                isRead = true,
                senderName = "Direction du collège",
                senderRole = "A",
                folderType = "archived",
                contentText = "Bonjour,\n\nLes pochettes de photos individuelles et de classe seront remises aux élèves lundi.",
            ),
        )

        val list = when {
            folderId > 0L -> received.filter { it.folderId == folderId }
            folderType == "sent" -> sent
            folderType == "archived" -> archived
            folderType == "draft" -> drafts
            else -> received
        }

        return MessagesPayload(
            folderType = folderType,
            folderId = folderId,
            messages = list,
            folders = folders,
            unreadCount = received.count { !it.isRead },
            receivedCount = received.size,
            sentCount = sent.size,
            draftCount = drafts.size,
            archivedCount = archived.size,
        )
    }

    fun createTimetablePayload(mondayIso: String, fridayIso: String): TimetablePayload {
        // Génère dynamiquement des créneaux complets Lun..Ven pour N'IMPORTE QUELLE semaine de l'année,
        // avec alternance légère Semaine A / Semaine B selon le numéro de semaine approximatif.
        val dates = listOf(0, 1, 2, 3, 4).map { addDaysIso(mondayIso, it) }
        val isWeekB = roughWeekIndex(mondayIso) % 2 == 1

        val slots = listOf(
            // Lundi (matin 4h + pause déjeuner + après-midi)
            TimetableSlot(id = "d_${dates[0]}_1", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[0]} 08:10", endDate = "${dates[0]} 09:05"),
            TimetableSlot(id = "d_${dates[0]}_2", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mrs Smith", room = "S.112", startDate = "${dates[0]} 09:10", endDate = "${dates[0]} 10:05", isModified = true),
            TimetableSlot(id = "d_${dates[0]}_3", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "Mme Bernard", room = "S.201", startDate = "${dates[0]} 10:20", endDate = "${dates[0]} 11:15"),
            TimetableSlot(id = "d_${dates[0]}_4", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[0]} 11:20", endDate = "${dates[0]} 12:15"),
            TimetableSlot(id = "d_${dates[0]}_5", subjectCode = "EPS", subjectName = "Éducation physique et sportive", teacherName = "M. Durand", room = "Gymnase", startDate = "${dates[0]} 14:00", endDate = "${dates[0]} 15:55"),
            // Mardi
            TimetableSlot(id = "d_${dates[1]}_1", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[1]} 08:10", endDate = "${dates[1]} 09:05"),
            TimetableSlot(id = "d_${dates[1]}_2", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[1]} 09:10", endDate = "${dates[1]} 10:05"),
            TimetableSlot(id = "d_${dates[1]}_3", subjectCode = "PHYS", subjectName = "Physique-Chimie", teacherName = "M. Petit", room = "Labo P1", startDate = "${dates[1]} 10:20", endDate = "${dates[1]} 11:15"),
            TimetableSlot(id = "d_${dates[1]}_4", subjectCode = "ESPA", subjectName = "Espagnol LV2", teacherName = "Sra Ruiz", room = "S.106", startDate = "${dates[1]} 11:20", endDate = "${dates[1]} 12:15"),
            TimetableSlot(id = "d_${dates[1]}_5", subjectCode = "SVT", subjectName = "Sciences de la vie et de la Terre", teacherName = "M. Moreau", room = "Labo S2", startDate = "${dates[1]} 14:00", endDate = "${dates[1]} 14:55", isCancelled = true),
            TimetableSlot(id = "d_${dates[1]}_6", subjectCode = if (isWeekB) "TECH" else "ARTS", subjectName = if (isWeekB) "Technologie" else "Arts plastiques", teacherName = if (isWeekB) "M. Girard" else "Mme Laurent", room = if (isWeekB) "Salle Info" else "Atelier Arts", startDate = "${dates[1]} 15:05", endDate = "${dates[1]} 16:00"),
            // Mercredi (matinée)
            TimetableSlot(id = "d_${dates[2]}_1", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mrs Smith", room = "S.108", startDate = "${dates[2]} 08:10", endDate = "${dates[2]} 09:05"),
            TimetableSlot(id = "d_${dates[2]}_2", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[2]} 09:10", endDate = "${dates[2]} 10:05"),
            TimetableSlot(id = "d_${dates[2]}_3", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "Mme Bernard", room = "S.201", startDate = "${dates[2]} 10:20", endDate = "${dates[2]} 11:15"),
            TimetableSlot(id = "d_${dates[2]}_4", subjectCode = if (isWeekB) "MUSI" else "TECH", subjectName = if (isWeekB) "Éducation musicale" else "Technologie", teacherName = if (isWeekB) "Mme Claire" else "M. Girard", room = if (isWeekB) "Salle Musique" else "Salle Info", startDate = "${dates[2]} 11:20", endDate = "${dates[2]} 12:15"),
            // Jeudi
            TimetableSlot(id = "d_${dates[3]}_1", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "Mme Bernard", room = "S.201", startDate = "${dates[3]} 08:10", endDate = "${dates[3]} 09:05"),
            TimetableSlot(id = "d_${dates[3]}_2", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[3]} 09:10", endDate = "${dates[3]} 10:05"),
            TimetableSlot(id = "d_${dates[3]}_3", subjectCode = "SVT", subjectName = "Sciences de la vie et de la Terre", teacherName = "M. Moreau", room = "Labo S2", startDate = "${dates[3]} 10:20", endDate = "${dates[3]} 11:15"),
            TimetableSlot(id = "d_${dates[3]}_4", subjectCode = "ESPA", subjectName = "Espagnol LV2", teacherName = "Sra Ruiz", room = "S.106", startDate = "${dates[3]} 11:20", endDate = "${dates[3]} 12:15"),
            TimetableSlot(id = "d_${dates[3]}_5", subjectCode = "PHYS", subjectName = "Physique-Chimie", teacherName = "M. Petit", room = "Labo P1", startDate = "${dates[3]} 14:00", endDate = "${dates[3]} 15:55"),
            // Vendredi
            TimetableSlot(id = "d_${dates[4]}_1", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[4]} 08:10", endDate = "${dates[4]} 09:05"),
            TimetableSlot(id = "d_${dates[4]}_2", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mrs Smith", room = "S.108", startDate = "${dates[4]} 09:10", endDate = "${dates[4]} 10:05"),
            TimetableSlot(id = "d_${dates[4]}_3", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[4]} 10:20", endDate = "${dates[4]} 11:15"),
            TimetableSlot(id = "d_${dates[4]}_4", subjectCode = if (isWeekB) "ARTS" else "MUSI", subjectName = if (isWeekB) "Arts plastiques" else "Éducation musicale", teacherName = if (isWeekB) "Mme Laurent" else "Mme Claire", room = if (isWeekB) "Atelier Arts" else "Salle Musique", startDate = "${dates[4]} 11:20", endDate = "${dates[4]} 12:15"),
            TimetableSlot(id = "d_${dates[4]}_5", subjectCode = "EPS", subjectName = "Éducation physique et sportive", teacherName = "M. Durand", room = "Gymnase", startDate = "${dates[4]} 14:00", endDate = "${dates[4]} 14:55"),
        )
        return TimetablePayload(dateDebut = mondayIso, dateFin = fridayIso, slots = slots)
    }

    fun createNotesPayloadForStudent(studentId: Long, todayIso: String = DEFAULT_TODAY_ISO): NotesPayloadDto =
        if (studentId == DemoLucasData.LUCAS_ID) DemoLucasData.createNotesPayload(todayIso) else createNotesPayload(todayIso)

    fun createRawEnvelopeJsonForStudent(studentId: Long, todayIso: String = DEFAULT_TODAY_ISO): String {
        val envelope = ApiEnvelope(
            code = 200,
            token = "",
            message = "",
            data = createNotesPayloadForStudent(studentId, todayIso),
        )
        return NotEdConfig.prettyJson.encodeToString(
            ApiEnvelope.serializer(NotesPayloadDto.serializer()),
            envelope,
        )
    }

    fun createHomeworkPayloadForStudent(studentId: Long, todayIso: String = DEFAULT_TODAY_ISO): HomeworkPayload =
        if (studentId == DemoLucasData.LUCAS_ID) DemoLucasData.createHomeworkPayload(todayIso) else createHomeworkPayload(todayIso)

    fun createMessagesPayloadForStudent(
        studentId: Long,
        folderType: String = "received",
        folderId: Long = 0L,
        todayIso: String = DEFAULT_TODAY_ISO,
    ): MessagesPayload =
        if (studentId == DemoLucasData.LUCAS_ID) {
            DemoLucasData.createMessagesPayload(folderType, folderId, todayIso)
        } else {
            createMessagesPayload(folderType, folderId, todayIso)
        }

    fun createTimetablePayloadForStudent(
        studentId: Long,
        mondayIso: String,
        fridayIso: String,
    ): TimetablePayload =
        if (studentId == DemoLucasData.LUCAS_ID) {
            DemoLucasData.createTimetablePayload(mondayIso, fridayIso)
        } else {
            createTimetablePayload(mondayIso, fridayIso)
        }

    private fun roughWeekIndex(isoDate: String): Int {
        val parts = isoDate.split("-")
        if (parts.size != 3) return 0
        val y = parts[0].toIntOrNull() ?: return 0
        val m = parts[1].toIntOrNull() ?: return 0
        val d = parts[2].toIntOrNull() ?: return 0
        var dayOfYear = d
        for (month in 1 until m) {
            dayOfYear += daysInMonth(y, month)
        }
        return (y * 52) + (dayOfYear / 7)
    }

    fun epochMillisToIso(epochMillis: Long): String {
        val z = (epochMillis / 86_400_000L) + 719_468L
        val era = (if (z >= 0) z else z - 146_096L) / 146_097L
        val doe = z - era * 146_097L
        val yoe = (doe - doe / 1_460L + doe / 36_524L - doe / 146_096L) / 365L
        var y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = doy - (153L * mp + 2L) / 5L + 1L
        val m = mp + (if (mp < 10L) 3L else -9L)
        if (m <= 2L) y += 1L
        return "${y.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
    }

    fun schoolYearStart(todayIso: String): Int {
        val parts = todayIso.split("-")
        if (parts.size != 3) return 2026
        val y = parts[0].toIntOrNull() ?: return 2026
        val m = parts[1].toIntOrNull() ?: return 2026
        return if (m >= 9) y else y - 1
    }

    /** Retourne `true` si la date ISO tombe un jour de semaine (lundi..vendredi). */
    fun isWeekdayIso(isoDate: String): Boolean {
        val dow = dayOfWeekIso(isoDate)
        return dow in 1..5
    }

    /** 1 = lundi .. 7 = dimanche (calcul pur via algorithme de Sakamoto). */
    private fun dayOfWeekIso(isoDate: String): Int {
        val parts = isoDate.split("-")
        if (parts.size != 3) return 1
        var y = parts[0].toIntOrNull() ?: return 1
        val m = parts[1].toIntOrNull() ?: return 1
        val d = parts[2].toIntOrNull() ?: return 1
        val t = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
        if (m < 3) y -= 1
        val sundayZero = (y + y / 4 - y / 100 + y / 400 + t[m - 1] + d) % 7
        return if (sundayZero == 0) 7 else sundayZero
    }

    /** Avance (`offset > 0`) ou recule (`offset < 0`) de `offset` jours de cours (Lun..Ven). */
    fun shiftSchoolDays(baseIso: String, offset: Int): String {
        if (offset == 0) return baseIso
        val step = if (offset > 0) 1 else -1
        var remaining = if (offset > 0) offset else -offset
        var current = baseIso
        while (remaining > 0) {
            current = addDaysIso(current, step)
            if (isWeekdayIso(current)) {
                remaining -= 1
            }
        }
        return current
    }

    private fun addDaysIso(isoDate: String, daysToAdd: Int): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        var y = parts[0].toIntOrNull() ?: return isoDate
        var m = parts[1].toIntOrNull() ?: return isoDate
        var d = (parts[2].toIntOrNull() ?: return isoDate) + daysToAdd
        while (d > daysInMonth(y, m)) {
            d -= daysInMonth(y, m)
            m += 1
            if (m > 12) {
                m = 1
                y += 1
            }
        }
        while (d < 1) {
            m -= 1
            if (m < 1) {
                m = 12
                y -= 1
            }
            d += daysInMonth(y, m)
        }
        return "${y.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
    }

    private fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
        else -> 30
    }
}
