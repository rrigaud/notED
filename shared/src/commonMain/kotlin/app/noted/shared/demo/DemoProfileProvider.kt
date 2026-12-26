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
 * Profil fictif réaliste d'élève de collège (3 trimestres complets) pour le mode Démo
 * et la validation App Store / Google Play sans identifiant scolaire privé.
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

    fun createNotesPayload(): NotesPayloadDto {
        val disciplines = listOf(
            DisciplineDto(id = 1, codeMatiere = "MATH", discipline = "Mathématiques", coef = 4.0),
            DisciplineDto(id = 2, codeMatiere = "FRAN", discipline = "Français", coef = 4.0),
            DisciplineDto(id = 3, codeMatiere = "ANGL", discipline = "Anglais LV1", coef = 3.0),
            DisciplineDto(id = 4, codeMatiere = "HIST", discipline = "Histoire-Géographie", coef = 3.0),
            DisciplineDto(id = 5, codeMatiere = "SVT", discipline = "Sciences de la vie et de la Terre", coef = 2.0),
            DisciplineDto(id = 6, codeMatiere = "PHYS", discipline = "Physique-Chimie", coef = 2.0),
            DisciplineDto(id = 7, codeMatiere = "EPS", discipline = "Éducation physique et sportive", coef = 1.0),
        )

        val periods = listOf(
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

        val notes = listOf(
            // Trimestre 1
            GradeDto(id = 101, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Nombres relatifs", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "12,8", minClasse = "6,5", maxClasse = "19", date = "2026-09-18"),
            GradeDto(id = 102, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Interrogation calcul littéral", valeur = "8,5", noteSur = "10", coef = "1", moyenneClasse = "6,8", minClasse = "3,5", maxClasse = "10", date = "2026-10-09"),
            GradeDto(id = 103, codePeriode = "A001", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Contrôle Pythagore", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "7", maxClasse = "19,5", date = "2026-11-12"),
            GradeDto(id = 104, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Dictée préparée", valeur = "13,5", noteSur = "20", coef = "1", moyenneClasse = "11,9", minClasse = "5", maxClasse = "18,5", date = "2026-09-24"),
            GradeDto(id = 105, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Rédaction fantastique", valeur = "14,5", noteSur = "20", coef = "2", moyenneClasse = "12,7", minClasse = "8", maxClasse = "18", date = "2026-10-20"),
            GradeDto(id = 106, codePeriode = "A001", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Lecture cursive", valeur = "Abs", noteSur = "20", coef = "1", moyenneClasse = "13,2", minClasse = "7", maxClasse = "18", date = "2026-11-10"),
            GradeDto(id = 107, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Compréhension orale", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,1", minClasse = "8,5", maxClasse = "19", date = "2026-09-29"),
            GradeDto(id = 108, codePeriode = "A001", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Expression écrite", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "13,4", minClasse = "7,5", maxClasse = "18,5", date = "2026-11-05"),
            GradeDto(id = 109, codePeriode = "A001", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Les Lumières", valeur = "14", noteSur = "20", coef = "2", moyenneClasse = "12,2", minClasse = "6", maxClasse = "18", date = "2026-10-04"),
            GradeDto(id = 110, codePeriode = "A001", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Croquis métropoles", valeur = "16", noteSur = "20", coef = "1", moyenneClasse = "13,6", minClasse = "8", maxClasse = "19", date = "2026-11-16"),
            GradeDto(id = 111, codePeriode = "A001", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Séismes et volcans", valeur = "15", noteSur = "20", coef = "2", moyenneClasse = "12,9", minClasse = "7", maxClasse = "18,5", date = "2026-10-14"),
            GradeDto(id = 112, codePeriode = "A001", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "TP mélanges", valeur = "17,5", noteSur = "20", coef = "1", moyenneClasse = "14,2", minClasse = "9", maxClasse = "19", date = "2026-10-02"),
            GradeDto(id = 113, codePeriode = "A001", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "Évaluation air & masse", valeur = "13,5", noteSur = "20", coef = "2", moyenneClasse = "11,8", minClasse = "6", maxClasse = "17,5", date = "2026-11-18"),
            GradeDto(id = 114, codePeriode = "A001", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Demi-fond", valeur = "16,5", noteSur = "20", coef = "1", moyenneClasse = "14,0", minClasse = "9,5", maxClasse = "19,5", date = "2026-11-08"),

            // Trimestre 2
            GradeDto(id = 201, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Fractions", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "12,5", minClasse = "6", maxClasse = "19,5", date = "2026-12-14"),
            GradeDto(id = 202, codePeriode = "A002", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Puissances", valeur = "17", noteSur = "20", coef = "2", moyenneClasse = "13,0", minClasse = "7", maxClasse = "20", date = "2027-01-22"),
            GradeDto(id = 203, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Commentaire poésie", valeur = "15", noteSur = "20", coef = "2", moyenneClasse = "12,9", minClasse = "7,5", maxClasse = "18,5", date = "2027-01-12"),
            GradeDto(id = 204, codePeriode = "A002", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Devoir non significatif", valeur = "10", noteSur = "20", coef = "1", nonSignificatif = true, moyenneClasse = "11,5", minClasse = "5", maxClasse = "17", date = "2027-01-28"),
            GradeDto(id = 205, codePeriode = "A002", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Exposé oral", valeur = "18", noteSur = "20", coef = "1", moyenneClasse = "14,8", minClasse = "10", maxClasse = "19,5", date = "2027-01-18"),
            GradeDto(id = 206, codePeriode = "A002", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Révolution française", valeur = "15,5", noteSur = "20", coef = "2", moyenneClasse = "12,8", minClasse = "6,5", maxClasse = "18,5", date = "2027-01-25"),
            GradeDto(id = 207, codePeriode = "A002", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Système nerveux", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,2", minClasse = "7", maxClasse = "19", date = "2027-02-05"),
            GradeDto(id = 208, codePeriode = "A002", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "Circuits électriques", valeur = "15", noteSur = "20", coef = "2", moyenneClasse = "12,6", minClasse = "6", maxClasse = "18,5", date = "2027-02-11"),
            GradeDto(id = 209, codePeriode = "A002", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Badminton", valeur = "17", noteSur = "20", coef = "1", moyenneClasse = "14,4", minClasse = "10", maxClasse = "19", date = "2027-02-19"),

            // Trimestre 3
            GradeDto(id = 301, codePeriode = "A003", codeMatiere = "MATH", libelleMatiere = "Mathématiques", devoir = "Statistiques", valeur = "18", noteSur = "20", coef = "2", moyenneClasse = "13,7", minClasse = "8", maxClasse = "20", date = "2027-04-02"),
            GradeDto(id = 302, codePeriode = "A003", codeMatiere = "FRAN", libelleMatiere = "Français", devoir = "Théâtre - analyse", valeur = "16", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "8", maxClasse = "19", date = "2027-04-15"),
            GradeDto(id = 303, codePeriode = "A003", codeMatiere = "ANGL", libelleMatiere = "Anglais LV1", devoir = "Contrôle final", valeur = "17,5", noteSur = "20", coef = "2", moyenneClasse = "14,3", minClasse = "9", maxClasse = "19,5", date = "2027-05-06"),
            GradeDto(id = 304, codePeriode = "A003", codeMatiere = "HIST", libelleMatiere = "Histoire-Géographie", devoir = "Mondialisation", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "13,5", minClasse = "7,5", maxClasse = "19", date = "2027-05-12"),
            GradeDto(id = 305, codePeriode = "A003", codeMatiere = "SVT", libelleMatiere = "Sciences de la vie et de la Terre", devoir = "Reproduction", valeur = "17", noteSur = "20", coef = "2", moyenneClasse = "13,8", minClasse = "8,5", maxClasse = "19", date = "2027-05-18"),
            GradeDto(id = 306, codePeriode = "A003", codeMatiere = "PHYS", libelleMatiere = "Physique-Chimie", devoir = "Lumière & vitesse", valeur = "16,5", noteSur = "20", coef = "2", moyenneClasse = "13,1", minClasse = "7", maxClasse = "19", date = "2027-05-21"),
            GradeDto(id = 307, codePeriode = "A003", codeMatiere = "EPS", libelleMatiere = "Éducation physique et sportive", devoir = "Acrosport", valeur = "18", noteSur = "20", coef = "1", moyenneClasse = "14,9", minClasse = "10,5", maxClasse = "19,5", date = "2027-05-25"),
        )

        return NotesPayloadDto(periodes = periods, notes = notes)
    }

    fun createRawEnvelopeJson(): String {
        val envelope = ApiEnvelope(
            code = 200,
            token = "",
            message = "",
            data = createNotesPayload(),
        )
        return NotEdConfig.prettyJson.encodeToString(
            ApiEnvelope.serializer(NotesPayloadDto.serializer()),
            envelope,
        )
    }

    fun createHomeworkPayload(): HomeworkPayload {
        val day1 = HomeworkDay(
            date = "2027-01-04",
            entries = listOf(
                HomeworkEntry(
                    id = "demo-hw-1",
                    date = "2027-01-04",
                    subjectCode = "MATH",
                    subjectName = "Mathématiques",
                    teacherName = "Mme Martin",
                    homeworkId = 9001L,
                    assignedDate = "2026-12-18",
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
                    date = "2027-01-04",
                    subjectCode = "FRAN",
                    subjectName = "Français",
                    teacherName = "M. Lefèvre",
                    homeworkId = 9002L,
                    assignedDate = "2026-12-17",
                    homeworkText = "Relire l'acte I de la pièce et préparer les 3 questions distribuées en classe.",
                    isDone = true,
                    isEvaluation = false,
                    sessionText = "Étude du portrait moral du personnage principal et relevé des champs lexicaux.",
                    hasHomework = true,
                    hasSessionContent = true,
                ),
            ),
        )
        val day2 = HomeworkDay(
            date = "2027-01-05",
            entries = listOf(
                HomeworkEntry(
                    id = "demo-hw-3",
                    date = "2027-01-05",
                    subjectCode = "HIST",
                    subjectName = "Histoire-Géographie",
                    teacherName = "Mme Bernard",
                    homeworkId = 9003L,
                    assignedDate = "2026-12-19",
                    homeworkText = "Évaluation sur la Révolution française (dates clés, définitions et étude de document).",
                    isDone = false,
                    isEvaluation = true,
                    sessionText = "Bilan du chapitre et méthode pour analyser un texte historique.",
                    hasHomework = true,
                    hasSessionContent = true,
                ),
                HomeworkEntry(
                    id = "demo-hw-4",
                    date = "2027-01-05",
                    subjectCode = "ANGL",
                    subjectName = "Anglais LV1",
                    teacherName = "Mrs Smith",
                    homeworkId = 9004L,
                    assignedDate = "2026-12-18",
                    homeworkText = "Apprendre le vocabulaire p. 42 et rédiger 5 phrases au prétérit.",
                    isDone = false,
                    isEvaluation = false,
                    sessionText = "Compréhension orale : London trip. Révision des verbes irréguliers.",
                    hasHomework = true,
                    hasSessionContent = true,
                ),
            ),
        )
        val day3 = HomeworkDay(
            date = "2027-01-07",
            entries = listOf(
                HomeworkEntry(
                    id = "demo-hw-5",
                    date = "2027-01-07",
                    subjectCode = "SVT",
                    subjectName = "Sciences de la vie et de la Terre",
                    teacherName = "M. Moreau",
                    homeworkId = 9005L,
                    assignedDate = "2026-12-20",
                    homeworkText = "Terminer la légende du schéma du système nerveux et coller la fiche dans le cahier.",
                    isDone = false,
                    isEvaluation = false,
                    sessionText = "Observation microscopique et construction du bilan sur le message nerveux.",
                    hasHomework = true,
                    hasSessionContent = true,
                ),
            ),
        )
        return HomeworkPayload(
            days = listOf(day1, day2, day3),
            availableDates = listOf("2027-01-04", "2027-01-05", "2027-01-07"),
            rawDetailKeys = emptyList(),
        )
    }

    fun createMessagesPayload(folderType: String = "received", folderId: Long = 0L): MessagesPayload {
        val folders = listOf(
            MessageFolder(id = 101L, name = "Sorties scolaires"),
            MessageFolder(id = 102L, name = "Administratif"),
        )
        val received = listOf(
            MailMessage(
                id = 5001L,
                subject = "Préparation du contrôle sur les fractions",
                date = "2026-12-22 17:42:00",
                isRead = false,
                senderName = "Mme Martin",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nPour préparer au mieux l'évaluation de lundi prochain sur les fractions, vous trouverez en pièce jointe une fiche de révision facultative avec la correction au dos.\n\nBon courage et bonnes vacances,\nMme Martin",
                attachments = listOf(
                    MessageAttachment(id = 1L, libelle = "Fiche_revision_fractions.pdf", type = "FICHIER_CDT", taille = 245000L),
                ),
            ),
            MailMessage(
                id = 5002L,
                subject = "Rappel : sortie au musée le 14 janvier",
                date = "2026-12-20 09:15:00",
                isRead = true,
                senderName = "Mme Bernard",
                senderRole = "P",
                folderType = "received",
                folderId = 101L,
                contentText = "Bonjour à tous,\n\nNous vous rappelons que la sortie au musée aura lieu le jeudi 14 janvier. Départ devant le collège à 8h30 et retour prévu vers 16h15.\n\nMerci de penser au pique-nique et de rapporter l'autorisation parentale signée avant le 8 janvier.\n\nCordialement,\nMme Bernard",
                attachments = listOf(
                    MessageAttachment(id = 2L, libelle = "Autorisation_parentale.pdf", type = "FICHIER_CDT", taille = 118000L),
                    MessageAttachment(id = 3L, libelle = "Programme_journee.pdf", type = "FICHIER_CDT", taille = 92000L),
                ),
            ),
            MailMessage(
                id = 5003L,
                subject = "Absence signalée du 18 décembre",
                date = "2026-12-18 14:05:00",
                isRead = false,
                senderName = "Vie scolaire",
                senderRole = "A",
                senderFunction = "CPE",
                folderType = "received",
                folderId = 102L,
                contentText = "Bonjour,\n\nL'élève a été noté absent le vendredi 18 décembre de 10h à 12h.\nMerci de bien vouloir justifier cette absence via EcoleDirecte ou le carnet de correspondance.\n\nLa vie scolaire",
            ),
            MailMessage(
                id = 5004L,
                subject = "Oral d'anglais – consignes et créneaux",
                date = "2026-12-15 16:30:00",
                isRead = true,
                senderName = "Mrs Smith",
                senderRole = "P",
                folderType = "received",
                contentText = "Hello!\n\nLes passages à l'oral auront lieu sur deux séances après les vacances (mardi 12 et jeudi 14 janvier). Pensez à préparer une fiche avec vos mots-clés uniquement (pas de texte rédigé).\n\nMrs Smith",
            ),
            MailMessage(
                id = 5005L,
                subject = "Informations de fin de trimestre",
                date = "2026-12-11 11:20:00",
                isRead = true,
                senderName = "Direction du collège",
                senderRole = "A",
                folderType = "received",
                folderId = 102L,
                contentText = "Chères familles,\n\nVous trouverez ci-joint le calendrier des événements du deuxième trimestre ainsi que les dates des conseils de classe.\n\nBien cordialement,\nLa direction",
                attachments = listOf(
                    MessageAttachment(id = 4L, libelle = "Calendrier_T2.pdf", type = "FICHIER_CDT", taille = 156000L),
                ),
            ),
            MailMessage(
                id = 5006L,
                subject = "Lecture cursive : choix du roman",
                date = "2026-12-09 18:10:00",
                isRead = true,
                senderName = "M. Lefèvre",
                senderRole = "P",
                folderType = "received",
                contentText = "Bonjour,\n\nPour la rentrée de janvier, chaque élève devra avoir choisi un roman parmi la liste distribuée en classe (disponible également au CDI).\n\nBonne lecture,\nM. Lefèvre",
            ),
        )
        val sent = listOf(
            MailMessage(
                id = 6001L,
                subject = "Justificatif d'absence du 18 décembre",
                date = "2026-12-18 18:50:00",
                isRead = true,
                senderName = "Vie scolaire",
                senderRole = "A",
                folderType = "sent",
                contentText = "Bonjour,\n\nVeuillez excuser l'absence de Camille le vendredi 18 décembre matin pour un rendez-vous médical.\n\nCordialement,",
            ),
        )
        val archived = listOf(
            MailMessage(
                id = 7001L,
                subject = "Réunion parents-professeurs de novembre",
                date = "2026-11-12 08:40:00",
                isRead = true,
                senderName = "M. Moreau",
                senderRole = "P",
                folderType = "archived",
                contentText = "Bonjour,\n\nLes créneaux de la réunion parents-professeurs du 19 novembre sont désormais disponibles. N'hésitez pas à me contacter si besoin.\n\nM. Moreau",
            ),
        )

        val list = when {
            folderId > 0L -> received.filter { it.folderId == folderId }
            folderType == "sent" -> sent
            folderType == "archived" -> archived
            folderType == "draft" -> emptyList()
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
            archivedCount = archived.size,
        )
    }

    fun createTimetablePayload(mondayIso: String, fridayIso: String): TimetablePayload {
        // Génère des dates ISO Lun..Ven à partir de `mondayIso` (format YYYY-MM-DD)
        val dates = listOf(0, 1, 2, 3, 4).map { addDaysIso(mondayIso, it) }
        val slots = listOf(
            // Lundi
            TimetableSlot(id = "d_${dates[0]}_1", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[0]} 08:10", endDate = "${dates[0]} 09:05"),
            TimetableSlot(id = "d_${dates[0]}_2", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mrs Smith", room = "S.112", startDate = "${dates[0]} 09:10", endDate = "${dates[0]} 10:05", isModified = true),
            TimetableSlot(id = "d_${dates[0]}_3", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "Mme Bernard", room = "S.201", startDate = "${dates[0]} 10:20", endDate = "${dates[0]} 11:15"),
            TimetableSlot(id = "d_${dates[0]}_4", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[0]} 11:20", endDate = "${dates[0]} 12:15"),
            TimetableSlot(id = "d_${dates[0]}_5", subjectCode = "EPS", subjectName = "Éducation physique et sportive", teacherName = "M. Durand", room = "Gymnase", startDate = "${dates[0]} 14:00", endDate = "${dates[0]} 15:55"),
            // Mardi
            TimetableSlot(id = "d_${dates[1]}_1", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[1]} 08:10", endDate = "${dates[1]} 09:05"),
            TimetableSlot(id = "d_${dates[1]}_2", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[1]} 09:10", endDate = "${dates[1]} 10:05"),
            TimetableSlot(id = "d_${dates[1]}_3", subjectCode = "PHYS", subjectName = "Physique-Chimie", teacherName = "M. Petit", room = "Labo P1", startDate = "${dates[1]} 10:20", endDate = "${dates[1]} 11:15"),
            TimetableSlot(id = "d_${dates[1]}_4", subjectCode = "SVT", subjectName = "Sciences de la vie et de la Terre", teacherName = "M. Moreau", room = "Labo S2", startDate = "${dates[1]} 14:00", endDate = "${dates[1]} 14:55", isCancelled = true),
            // Mercredi
            TimetableSlot(id = "d_${dates[2]}_1", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mrs Smith", room = "S.108", startDate = "${dates[2]} 08:10", endDate = "${dates[2]} 09:05"),
            TimetableSlot(id = "d_${dates[2]}_2", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[2]} 09:10", endDate = "${dates[2]} 10:05"),
            TimetableSlot(id = "d_${dates[2]}_3", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "Mme Bernard", room = "S.201", startDate = "${dates[2]} 10:20", endDate = "${dates[2]} 11:15"),
            // Jeudi
            TimetableSlot(id = "d_${dates[3]}_1", subjectCode = "HIST", subjectName = "Histoire-Géographie", teacherName = "Mme Bernard", room = "S.201", startDate = "${dates[3]} 08:10", endDate = "${dates[3]} 09:05"),
            TimetableSlot(id = "d_${dates[3]}_2", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[3]} 09:10", endDate = "${dates[3]} 10:05"),
            TimetableSlot(id = "d_${dates[3]}_3", subjectCode = "SVT", subjectName = "Sciences de la vie et de la Terre", teacherName = "M. Moreau", room = "Labo S2", startDate = "${dates[3]} 10:20", endDate = "${dates[3]} 11:15"),
            TimetableSlot(id = "d_${dates[3]}_4", subjectCode = "PHYS", subjectName = "Physique-Chimie", teacherName = "M. Petit", room = "Labo P1", startDate = "${dates[3]} 14:00", endDate = "${dates[3]} 15:55"),
            // Vendredi
            TimetableSlot(id = "d_${dates[4]}_1", subjectCode = "MATH", subjectName = "Mathématiques", teacherName = "Mme Martin", room = "S.204", startDate = "${dates[4]} 08:10", endDate = "${dates[4]} 09:05"),
            TimetableSlot(id = "d_${dates[4]}_2", subjectCode = "ANGL", subjectName = "Anglais LV1", teacherName = "Mrs Smith", room = "S.108", startDate = "${dates[4]} 09:10", endDate = "${dates[4]} 10:05"),
            TimetableSlot(id = "d_${dates[4]}_3", subjectCode = "FRAN", subjectName = "Français", teacherName = "M. Lefèvre", room = "S.102", startDate = "${dates[4]} 10:20", endDate = "${dates[4]} 11:15"),
            TimetableSlot(id = "d_${dates[4]}_4", subjectCode = "EPS", subjectName = "Éducation physique et sportive", teacherName = "M. Durand", room = "Gymnase", startDate = "${dates[4]} 14:00", endDate = "${dates[4]} 14:55"),
        )
        return TimetablePayload(dateDebut = mondayIso, dateFin = fridayIso, slots = slots)
    }

    private fun addDaysIso(isoDate: String, daysToAdd: Int): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        var y = parts[0].toIntOrNull() ?: return isoDate
        var m = parts[1].toIntOrNull() ?: return isoDate
        var d = (parts[2].toIntOrNull() ?: return isoDate) + daysToAdd
        while (true) {
            val dim = daysInMonth(y, m)
            if (d <= dim) break
            d -= dim
            m += 1
            if (m > 12) {
                m = 1
                y += 1
            }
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
