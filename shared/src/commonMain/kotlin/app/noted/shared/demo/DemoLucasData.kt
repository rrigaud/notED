package app.noted.shared.demo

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
import app.noted.shared.model.TimetablePayload
import app.noted.shared.model.TimetableSlot

/**
 * Jeu de données complet et distinct pour **Lucas Martin** (6ème A, `999002L`),
 * le petit frère de Camille en mode Démo.
 */
internal object DemoLucasData {
    const val LUCAS_ID = 999002L

    private fun rebaseSchoolYear(dateIso: String, schoolStartYear: Int): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        val year = parts[0].toIntOrNull() ?: return dateIso
        val offset = year - 2026
        val targetYear = schoolStartYear + offset
        return "${targetYear.toString().padStart(4, '0')}-${parts[1]}-${parts[2]}"
    }

    fun createNotesPayload(todayIso: String): NotesPayloadDto {
        val y0 = DemoProfileProvider.schoolYearStart(todayIso)
        val disciplines = listOf(
            DisciplineDto(id = 101, codeMatiere = "MATH", discipline = "Mathématiques", coef = 4.0),
            DisciplineDto(id = 102, codeMatiere = "FRAN", discipline = "Français", coef = 4.0),
            DisciplineDto(id = 103, codeMatiere = "ANGL", discipline = "Anglais LV1", coef = 3.0),
            DisciplineDto(id = 104, codeMatiere = "HIST", discipline = "Histoire-Géographie", coef = 3.0),
            DisciplineDto(id = 105, codeMatiere = "SVT", discipline = "Sciences et technologie", coef = 3.0),
            DisciplineDto(id = 106, codeMatiere = "ARTS", discipline = "Arts plastiques", coef = 1.0),
            DisciplineDto(id = 107, codeMatiere = "MUSI", discipline = "Éducation musicale", coef = 1.0),
            DisciplineDto(id = 108, codeMatiere = "EPS", discipline = "Éducation physique et sportive", coef = 1.0),
        )

        val periods = listOf(
            PeriodDto(
                idPeriode = "A001",
                codePeriode = "A001",
                periode = "Trimestre 1",
                dateDebut = rebaseSchoolYear("2026-09-01", y0),
                dateFin = rebaseSchoolYear("2026-11-30", y0),
                ensembleMatieres = EnsembleMatieresDto(disciplines = disciplines),
            ),
            PeriodDto(
                idPeriode = "A002",
                codePeriode = "A002",
                periode = "Trimestre 2",
                dateDebut = rebaseSchoolYear("2026-12-01", y0),
                dateFin = rebaseSchoolYear("2027-03-07", y0),
                ensembleMatieres = EnsembleMatieresDto(disciplines = disciplines),
            ),
            PeriodDto(
                idPeriode = "A003",
                codePeriode = "A003",
                periode = "Trimestre 3",
                dateDebut = rebaseSchoolYear("2027-03-08", y0),
                dateFin = rebaseSchoolYear("2027-06-30", y0),
                ensembleMatieres = EnsembleMatieresDto(disciplines = disciplines),
            ),
        )

        val rawNotes = listOf(
            // ==================== TRIMESTRE 1 ====================
            GradeDto(id = 1101, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Nombres entiers & décimaux", valeur = "13", noteSur = "20", coef = "2", moyenneClasse = "12,9", minClasse = "6", maxClasse = "19,5", date = "2026-09-21"),
            GradeDto(id = 1102, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Tables & calcul mental", valeur = "4", noteSur = "5", coef = "0,5", moyenneClasse = "3,7", minClasse = "1,5", maxClasse = "5", date = "2026-10-12"),
            GradeDto(id = 1103, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Droites parallèles et perpendiculaires", valeur = "14,5", noteSur = "20", coef = "2", moyenneClasse = "13,2", minClasse = "7", maxClasse = "19", date = "2026-11-13"),

            GradeDto(id = 1104, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Dictée de rentrée", valeur = "11,5", noteSur = "20", coef = "1", moyenneClasse = "12,1", minClasse = "5,5", maxClasse = "18,5", date = "2026-09-25"),
            GradeDto(id = 1105, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Récit de monstre mythologique", valeur = "14", noteSur = "20", coef = "2", moyenneClasse = "13,0", minClasse = "8", maxClasse = "18", date = "2026-10-22"),
            GradeDto(id = 1106, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Poésie — récitation", valeur = "8,5", noteSur = "10", coef = "1", moyenneClasse = "7,9", minClasse = "5", maxClasse = "10", date = "2026-11-17"),

            GradeDto(id = 1107, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Introduce yourself", valeur = "15", noteSur = "20", coef = "1", moyenneClasse = "13,8", minClasse = "8", maxClasse = "19", date = "2026-10-01"),
            GradeDto(id = 1108, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Classroom English", valeur = "7,5", noteSur = "10", coef = "0,5", moyenneClasse = "7,2", minClasse = "4", maxClasse = "10", date = "2026-10-19"),
            GradeDto(id = 1109, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "My family & pets", valeur = "13,5", noteSur = "20", coef = "2", moyenneClasse = "13,0", minClasse = "7,5", maxClasse = "18,5", date = "2026-11-16"),

            GradeDto(id = 1110, codePeriode = "A001", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Les débuts de l'humanité", valeur = "12,5", noteSur = "20", coef = "2", moyenneClasse = "12,4", minClasse = "6,5", maxClasse = "18", date = "2026-10-06"),
            GradeDto(id = 1111, codePeriode = "A001", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Repères — planisphère", valeur = "15", noteSur = "20", coef = "1", moyenneClasse = "13,1", minClasse = "7", maxClasse = "19", date = "2026-11-20"),

            GradeDto(id = 1112, codePeriode = "A001", codeMatiere = "SVT", libelleMatiere = "Sciences et technologie", devoir = "Sortie biodiversité — herbier", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "14,0", minClasse = "9", maxClasse = "19", date = "2026-10-15"),
            GradeDto(id = 1113, codePeriode = "A001", codeMatiere = "SVT", libelleMatiere = "Sciences et technologie", devoir = "Matière & états de l'eau", valeur = "14", noteSur = "20", coef = "2", moyenneClasse = "12,8", minClasse = "6,5", maxClasse = "18,5", date = "2026-11-24"),

            GradeDto(id = 1114, codePeriode = "A001", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Couleurs chaudes & froides", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,8", minClasse = "10", maxClasse = "19,5", date = "2026-10-19"),
            GradeDto(id = 1115, codePeriode = "A001", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Percussions corporelles", valeur = "15,5", noteSur = "20", coef = "1", moyenneClasse = "14,2", minClasse = "10", maxClasse = "19", date = "2026-11-09"),
            GradeDto(id = 1116, codePeriode = "A001", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Course d'endurance", valeur = "14,5", noteSur = "20", coef = "1", moyenneClasse = "13,8", minClasse = "9", maxClasse = "19", date = "2026-11-12"),

            // ==================== TRIMESTRE 2 ====================
            GradeDto(id = 1201, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Division euclidienne", valeur = "14", noteSur = "20", coef = "2", moyenneClasse = "12,6", minClasse = "6", maxClasse = "19", date = "2026-12-15"),
            GradeDto(id = 1202, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Fractions simples", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "7", maxClasse = "19,5", date = "2027-01-21"),
            GradeDto(id = 1203, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Quiz périmètres", valeur = "4,5", noteSur = "5", coef = "0,5", moyenneClasse = "3,4", minClasse = "1,5", maxClasse = "5", date = "2026-12-22"),

            GradeDto(id = 1204, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Fables de La Fontaine", valeur = "13", noteSur = "20", coef = "2", moyenneClasse = "12,8", minClasse = "7", maxClasse = "18,5", date = "2027-01-14"),
            GradeDto(id = 1205, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Exercice entraînement accord", valeur = "11", noteSur = "20", coef = "1", nonSignificatif = true, moyenneClasse = "12,0", minClasse = "6", maxClasse = "18", date = "2027-01-26"),
            GradeDto(id = 1206, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Dictée bilan n°2", valeur = "13,5", noteSur = "20", coef = "1", moyenneClasse = "12,3", minClasse = "5,5", maxClasse = "18,5", date = "2027-02-18"),

            GradeDto(id = 1207, codePeriode = "A002", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Dialogue at school", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "14,2", minClasse = "9", maxClasse = "19", date = "2027-01-19"),
            GradeDto(id = 1208, codePeriode = "A002", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Vocabulary — hobbies", valeur = "8", noteSur = "10", coef = "1", moyenneClasse = "7,3", minClasse = "4,5", maxClasse = "10", date = "2027-02-11"),

            GradeDto(id = 1209, codePeriode = "A002", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "L'Égypte des pharaons", valeur = "14,5", noteSur = "20", coef = "2", moyenneClasse = "13,0", minClasse = "7", maxClasse = "18,5", date = "2027-01-27"),
            GradeDto(id = 1210, codePeriode = "A002", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Habiter une métropole", valeur = "13", noteSur = "20", coef = "1", moyenneClasse = "12,6", minClasse = "6,5", maxClasse = "18", date = "2027-02-22"),

            GradeDto(id = 1211, codePeriode = "A002", codeMatiere = "SVT", libelleMatiere = "Sciences et technologie", devoir = "Chaîne alimentaire", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "13,6", minClasse = "8", maxClasse = "19", date = "2027-02-04"),
            GradeDto(id = 1212, codePeriode = "A002", codeMatiere = "SVT", libelleMatiere = "Sciences et technologie", devoir = "Construction pont en papier", valeur = "18", noteSur = "20", coef = "1", moyenneClasse = "14,7", minClasse = "9,5", maxClasse = "20", date = "2026-12-18"),

            GradeDto(id = 1213, codePeriode = "A002", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Collage cubiste", valeur = "16,5", noteSur = "20", coef = "1", moyenneClasse = "14,4", minClasse = "10", maxClasse = "19", date = "2027-01-29"),
            GradeDto(id = 1214, codePeriode = "A002", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Familles d'instruments", valeur = "Abs", noteSur = "20", coef = "1", moyenneClasse = "13,9", minClasse = "8,5", maxClasse = "18,5", date = "2027-02-06"),
            GradeDto(id = 1215, codePeriode = "A002", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Tennis de table", valeur = "15,5", noteSur = "20", coef = "1", moyenneClasse = "14,1", minClasse = "9,5", maxClasse = "19", date = "2027-02-19"),

            // ==================== TRIMESTRE 3 ====================
            GradeDto(id = 1301, codePeriode = "A003", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Symétrie axiale", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,5", minClasse = "7,5", maxClasse = "19,5", date = "2027-04-06"),
            GradeDto(id = 1302, codePeriode = "A003", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Aires et volumes", valeur = "15", noteSur = "20", coef = "2", moyenneClasse = "13,0", minClasse = "6,5", maxClasse = "19", date = "2027-05-18"),

            GradeDto(id = 1303, codePeriode = "A003", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Compréhension — L'Odyssée", valeur = "14,5", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "7,5", maxClasse = "18,5", date = "2027-04-20"),
            GradeDto(id = 1304, codePeriode = "A003", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Oral — My dream trip", valeur = "16,5", noteSur = "20", coef = "1,5", moyenneClasse = "14,4", minClasse = "9", maxClasse = "19,5", date = "2027-05-11"),
            GradeDto(id = 1305, codePeriode = "A003", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Rome antique", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "13,2", minClasse = "7", maxClasse = "19", date = "2027-05-14"),
            GradeDto(id = 1306, codePeriode = "A003", codeMatiere = "SVT", libelleMatiere = "Sciences et technologie", devoir = "Maquette système solaire", valeur = "17,5", noteSur = "20", coef = "2", moyenneClasse = "14,5", minClasse = "9,5", maxClasse = "20", date = "2027-05-20"),
            GradeDto(id = 1307, codePeriode = "A003", codeMatiere = "ARTS", libelleMatiere = "Arts plastiques", devoir = "Bestiaire imaginaire", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "15,0", minClasse = "10,5", maxClasse = "19,5", date = "2027-05-21"),
            GradeDto(id = 1308, codePeriode = "A003", codeMatiere = "MUSI", libelleMatiere = "Éducation musicale", devoir = "Chant final — chorale 6e", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "14,6", minClasse = "10", maxClasse = "19", date = "2027-05-27"),
            GradeDto(id = 1309, codePeriode = "A003", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Vitesse & saut en longueur", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "14,2", minClasse = "9,5", maxClasse = "19,5", date = "2027-06-03"),
        )

        return NotesPayloadDto(
            periodes = periods,
            notes = rawNotes.map { it.copy(date = rebaseSchoolYear(it.date, y0)) },
        )
    }

    fun createHomeworkPayload(todayIso: String): HomeworkPayload {
        val past3 = DemoProfileProvider.shiftSchoolDays(todayIso, -3)
        val past1 = DemoProfileProvider.shiftSchoolDays(todayIso, -1)
        val due1 = DemoProfileProvider.shiftSchoolDays(todayIso, 1)
        val due2 = DemoProfileProvider.shiftSchoolDays(todayIso, 2)
        val due3 = DemoProfileProvider.shiftSchoolDays(todayIso, 3)
        val due5 = DemoProfileProvider.shiftSchoolDays(todayIso, 5)
        val due7 = DemoProfileProvider.shiftSchoolDays(todayIso, 7)

        val entries = listOf(
            HomeworkEntry(
                id = "l_past1",
                date = past3,
                subjectCode = "MATH",
                subjectName = "Mathématiques",
                isDone = true,
                sessionText = "Correction de la fiche fractions. Découverte des fractions égales avec quadrillage.",
                hasSessionContent = true,
            ),
            HomeworkEntry(
                id = "l_past2",
                date = past1,
                subjectCode = "SVT",
                subjectName = "Sciences et technologie",
                isDone = true,
                sessionText = "Observation de feuilles d'arbres à la loupe binoculaire et dessin d'observation.",
                hasSessionContent = true,
            ),
            HomeworkEntry(
                id = "l_hw1",
                date = due1,
                subjectCode = "MATH",
                subjectName = "Mathématiques",
                homeworkText = "Exercices n°4, 5 et 6 page 72 sur les fractions. Penser à la règle graduée.",
                isDone = false,
                assignedDate = past1,
                hasHomework = true,
                homeworkDocuments = listOf(
                    HomeworkDocument(id = 2001L, libelle = "Fiche_fractions_6A.pdf", type = "FICHIER_CDT"),
                ),
            ),
            HomeworkEntry(
                id = "l_hw2",
                date = due1,
                subjectCode = "ANGL",
                subjectName = "Anglais LV1",
                homeworkText = "Apprendre le vocabulaire des loisirs (hobbies) dans le cahier. Mini-interro orale.",
                isDone = true,
                assignedDate = past3,
                hasHomework = true,
            ),
            HomeworkEntry(
                id = "l_hw3",
                date = due2,
                subjectCode = "FRAN",
                subjectName = "Français",
                homeworkText = "Évaluation sur les fables de La Fontaine : relire « Le Corbeau et le Renard » et la leçon de conjugaison.",
                isDone = false,
                isEvaluation = true,
                assignedDate = past3,
                hasHomework = true,
            ),
            HomeworkEntry(
                id = "l_hw4",
                date = due2,
                subjectCode = "HIST",
                subjectName = "Histoire-Géographie",
                homeworkText = "Colorier la carte de l'Égypte antique et coller la légende proprement.",
                isDone = false,
                assignedDate = past1,
                hasHomework = true,
            ),
            HomeworkEntry(
                id = "l_hw5",
                date = due3,
                subjectCode = "SVT",
                subjectName = "Sciences et technologie",
                homeworkText = "Apporter une boîte à chaussures et des ciseaux pour la maquette du système solaire.",
                isDone = false,
                assignedDate = past1,
                hasHomework = true,
            ),
            HomeworkEntry(
                id = "l_hw6",
                date = due5,
                subjectCode = "ARTS",
                subjectName = "Arts plastiques",
                homeworkText = "Terminer le collage géométrique (format A3) et apporter la pochette de feutres.",
                isDone = false,
                assignedDate = past3,
                hasHomework = true,
            ),
            HomeworkEntry(
                id = "l_hw7",
                date = due7,
                subjectCode = "MATH",
                subjectName = "Mathématiques",
                homeworkText = "Contrôle bilan de géométrie (droites parallèles, perpendiculaires et périmètres). Apporter l'équerre.",
                isDone = false,
                isEvaluation = true,
                assignedDate = past1,
                hasHomework = true,
            ),
        )

        val days = entries.groupBy { it.date }.entries.sortedBy { it.key }.map { (date, list) ->
            HomeworkDay(date = date, entries = list)
        }
        return HomeworkPayload(days = days)
    }

    fun createMessagesPayload(folderType: String, folderId: Long, todayIso: String): MessagesPayload {
        fun msgDate(daysAgo: Int, time: String): String {
            val d = DemoProfileProvider.shiftSchoolDays(todayIso, -daysAgo)
            return "$d $time"
        }

        val folders = listOf(
            MessageFolder(id = 201L, name = "Sorties 6e A"),
        )

        val received = listOf(
            MailMessage(
                id = 8001L,
                subject = "Sortie au planétarium — autorisation",
                date = msgDate(1, "17:40:00"),
                isRead = false,
                senderName = "Mme Roux",
                senderRole = "P",
                folderType = "received",
                folderId = 201L,
                contentText = "Bonjour,\n\nLa classe de 6ème A se rendra au planétarium jeudi prochain. Merci de signer et rendre le coupon joint avant mardi.\n\nBien cordialement,\nMme Roux",
                attachments = listOf(
                    MessageAttachment(id = 8801L, libelle = "Autorisation_Planetarium_6A.pdf", type = "PIECE_JOINTE"),
                ),
            ),
            MailMessage(
                id = 8002L,
                subject = "Oubli de carnet de liaison",
                date = msgDate(2, "12:10:00"),
                isRead = false,
                senderName = "Vie scolaire",
                senderRole = "A",
                senderFunction = "CPE",
                folderType = "received",
                contentText = "Bonjour,\n\nLucas a oublié son carnet de liaison ce matin à la grille. Il est disponible au bureau de la vie scolaire.\n\nCordialement,\nLa vie scolaire",
            ),
            MailMessage(
                id = 8003L,
                subject = "Fiches d'exercices fractions",
                date = msgDate(4, "18:25:00"),
                isRead = true,
                senderName = "M. Bernard",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour à tous,\n\nVous trouverez dans le cahier de textes la fiche de révision sur les fractions pour la semaine prochaine.\n\nM. Bernard",
            ),
            MailMessage(
                id = 8004L,
                subject = "Rappel tenue EPS gymnase",
                date = msgDate(7, "08:50:00"),
                isRead = true,
                senderName = "M. Garnier",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nMerci de prévoir une paire de baskets propres réservée à l'intérieur pour le cycle de tennis de table.\n\nM. Garnier",
            ),
            MailMessage(
                id = 8005L,
                subject = "Bienvenue en 6ème A !",
                date = msgDate(35, "17:00:00"),
                isRead = true,
                senderName = "Mme Perrin",
                senderRole = "P",
                folderType = "received",
                contentText = "Chers parents,\n\nToute l'équipe de 6ème A souhaite une très belle année de découverte au collège à Lucas et à ses camarades.\n\nMme Perrin (Professeure principale)",
            ),
        )

        val sent = listOf(
            MailMessage(
                id = 8501L,
                subject = "Autorisation sortie planétarium",
                date = msgDate(0, "19:15:00"),
                isRead = true,
                senderName = "Mme Roux",
                senderRole = "P",
                folderType = "sent",
                contentText = "Bonsoir madame,\n\nLucas vous remettra l'autorisation signée dès demain matin.\n\nCordialement,",
            ),
        )

        val list = when {
            folderId > 0L -> received.filter { it.folderId == folderId }
            folderType == "sent" -> sent
            folderType == "draft" -> emptyList()
            folderType == "archived" -> emptyList()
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
            draftCount = 0,
            archivedCount = 0,
        )
    }

    fun createTimetablePayload(mondayIso: String, fridayIso: String): TimetablePayload {
        val dates = listOf(0, 1, 2, 3, 4).map { DemoProfileProvider.shiftSchoolDays(mondayIso, it) }
        val isWeekB = mondayIso.takeLast(2).toIntOrNull()?.let { (it / 7) % 2 == 1 } ?: false

        val slots = listOf(
            // Lundi (Lucas - 6ème A)
            TimetableSlot(id = "l_${dates[0]}_1", subjectCode = "FRAN", subjectName = "Français", teacherName = "Mme Perrin", room = "S.104", startDate = "${dates[0]} 08:10", endDate = "${dates[0]} 09:05"),
            TimetableSlot(id = "l_${dates[0]}_2", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "M. Bernard", room = "S.206", startDate = "${dates[0]} 09:10", endDate = "${dates[0]} 10:05"),
            TimetableSlot(id = "l_${dates[0]}_3", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mr Taylor", room = "S.110", startDate = "${dates[0]} 10:20", endDate = "${dates[0]} 11:15"),
            TimetableSlot(id = "l_${dates[0]}_4", subjectCode = "SVT", subjectName = "Sciences et technologie", teacherName = "Mme Roux", room = "Labo S1", startDate = "${dates[0]} 14:00", endDate = "${dates[0]} 15:55"),
            // Mardi
            TimetableSlot(id = "l_${dates[1]}_1", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "M. Bernard", room = "S.206", startDate = "${dates[1]} 08:10", endDate = "${dates[1]} 09:05"),
            TimetableSlot(id = "l_${dates[1]}_2", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "M. Fabre", room = "S.203", startDate = "${dates[1]} 09:10", endDate = "${dates[1]} 10:05", isModified = true),
            TimetableSlot(id = "l_${dates[1]}_3", subjectCode = "EPS", subjectName = "Éducation physique et sportive", teacherName = "M. Garnier", room = "Gymnase", startDate = "${dates[1]} 10:20", endDate = "${dates[1]} 12:15"),
            TimetableSlot(id = "l_${dates[1]}_4", subjectCode = if (isWeekB) "ARTS" else "MUSI", subjectName = if (isWeekB) "Arts plastiques" else "Éducation musicale", teacherName = if (isWeekB) "Mme Laurent" else "Mme Claire", room = if (isWeekB) "Atelier Arts" else "Salle Musique", startDate = "${dates[1]} 14:00", endDate = "${dates[1]} 14:55"),
            // Mercredi (matin)
            TimetableSlot(id = "l_${dates[2]}_1", subjectCode = "FRAN", subjectName = "Français", teacherName = "Mme Perrin", room = "S.104", startDate = "${dates[2]} 08:10", endDate = "${dates[2]} 09:05"),
            TimetableSlot(id = "l_${dates[2]}_2", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mr Taylor", room = "S.110", startDate = "${dates[2]} 09:10", endDate = "${dates[2]} 10:05"),
            TimetableSlot(id = "l_${dates[2]}_3", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "M. Bernard", room = "S.206", startDate = "${dates[2]} 10:20", endDate = "${dates[2]} 11:15"),
            // Jeudi
            TimetableSlot(id = "l_${dates[3]}_1", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "M. Fabre", room = "S.203", startDate = "${dates[3]} 08:10", endDate = "${dates[3]} 09:05"),
            TimetableSlot(id = "l_${dates[3]}_2", subjectCode = "SVT", subjectName = "Sciences et technologie", teacherName = "Mme Roux", room = "Labo S1", startDate = "${dates[3]} 09:10", endDate = "${dates[3]} 10:05", isCancelled = true),
            TimetableSlot(id = "l_${dates[3]}_3", subjectCode = "FRAN", subjectName = "Français", teacherName = "Mme Perrin", room = "S.104", startDate = "${dates[3]} 10:20", endDate = "${dates[3]} 11:15"),
            TimetableSlot(id = "l_${dates[3]}_4", subjectCode = "EPS", subjectName = "Éducation physique et sportive", teacherName = "M. Garnier", room = "Gymnase", startDate = "${dates[3]} 14:00", endDate = "${dates[3]} 14:55"),
            // Vendredi
            TimetableSlot(id = "l_${dates[4]}_1", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mr Taylor", room = "S.110", startDate = "${dates[4]} 08:10", endDate = "${dates[4]} 09:05"),
            TimetableSlot(id = "l_${dates[4]}_2", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "M. Bernard", room = "S.206", startDate = "${dates[4]} 09:10", endDate = "${dates[4]} 10:05"),
            TimetableSlot(id = "l_${dates[4]}_3", subjectCode = "FRAN", subjectName = "Français", teacherName = "Mme Perrin", room = "S.104", startDate = "${dates[4]} 10:20", endDate = "${dates[4]} 11:15"),
            TimetableSlot(id = "l_${dates[4]}_4", subjectCode = if (isWeekB) "MUSI" else "ARTS", subjectName = if (isWeekB) "Éducation musicale" else "Arts plastiques", teacherName = if (isWeekB) "Mme Claire" else "Mme Laurent", room = if (isWeekB) "Salle Musique" else "Atelier Arts", startDate = "${dates[4]} 11:20", endDate = "${dates[4]} 12:15"),
        )
        return TimetablePayload(dateDebut = mondayIso, dateFin = fridayIso, slots = slots)
    }
}
