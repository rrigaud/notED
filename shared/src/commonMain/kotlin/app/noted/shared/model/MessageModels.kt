package app.noted.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class MessageFolder(
    val id: Long,
    val name: String,
    val type: String = "custom",
)

@Serializable
data class MessageAttachment(
    val id: Long = 0L,
    val libelle: String = "",
    val type: String = "",
    val taille: Long = 0L,
)

@Serializable
data class MailMessage(
    val id: Long,
    val subject: String,
    val date: String,
    val isRead: Boolean = true,
    val isAnswered: Boolean = false,
    val isTransferred: Boolean = false,
    val senderName: String = "",
    val senderRole: String = "",
    val senderFunction: String = "",
    val senderId: Long = 0L,
    val folderType: String = "received",
    val folderId: Long = 0L,
    val contentText: String = "",
    val attachments: List<MessageAttachment> = emptyList(),
)

@Serializable
data class MessageDetail(
    val id: Long,
    val contentText: String = "",
    val isRead: Boolean = true,
    val attachments: List<MessageAttachment> = emptyList(),
)

@Serializable
data class MessagesPayload(
    val folderType: String = "received",
    val folderId: Long = 0L,
    val messages: List<MailMessage> = emptyList(),
    val folders: List<MessageFolder> = emptyList(),
    val unreadCount: Int = 0,
    val receivedCount: Int? = null,
    val sentCount: Int? = null,
    val draftCount: Int? = null,
    val archivedCount: Int? = null,
    val rawDetailKeys: List<String> = emptyList(),
)
