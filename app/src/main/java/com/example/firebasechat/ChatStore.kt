package com.example.firebasechat

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

internal data class Person(val id: String, val name: String)
internal data class Preview(val text: String, val timestamp: Timestamp?)
internal data class ConversationRow(val person: Person, val preview: Preview?)
internal data class Message(val id: String, val senderId: String, val text: String, val timestamp: Timestamp?)

internal fun DocumentSnapshot.messageTime() =
    getTimestamp("timestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

internal class ChatStore {
    val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    val users = db.collection("users")
    val directory = db.collection("directory")
    private val previews = db.collection("chatPreviews")

    fun saveProfile(user: FirebaseUser, name: String) = db.batch()
        .set(users.document(user.uid), mapOf("uid" to user.uid, "name" to name, "email" to user.email.orEmpty()))
        .set(directory.document(user.uid), mapOf("name" to name))
        .commit()

    private fun messages(first: String, second: String) =
        db.collection("inboxes").document(first)
            .collection("peers").document(second).collection("messages")

    fun listenToPreviews(uid: String) = previews.whereArrayContains("members", uid)

    fun recentMessages(me: String, peer: String): Query {
        val (first, second) = listOf(me, peer).sorted()
        return messages(first, second).orderBy("timestamp", Query.Direction.DESCENDING).limit(100)
    }

    fun send(me: String, peer: String, text: String): com.google.android.gms.tasks.Task<Void> {
        val (first, second) = listOf(me, peer).sorted()
        val preview = previews.document("${first}_${second}")
        val message = messages(first, second).document()
        return db.batch()
            .set(message, mapOf("senderId" to me, "text" to text, "timestamp" to FieldValue.serverTimestamp()))
            .set(
                preview,
                mapOf(
                    "members" to listOf(first, second),
                    "lastMessage" to text,
                    "lastMessageId" to message.id,
                    "timestamp" to FieldValue.serverTimestamp(),
                ),
            )
            .commit()
    }
}
