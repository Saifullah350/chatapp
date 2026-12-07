package com.example.firebasechat

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.ListenerRegistration
import java.text.DateFormat

class MainActivity : Activity() {
    private val store by lazy { ChatStore() }
    private val green = Color.rgb(23, 99, 79)
    private val mint = Color.rgb(222, 239, 228)
    private val border = Color.rgb(221, 229, 222)
    private val ink = Color.rgb(24, 47, 39)
    private val muted = Color.rgb(82, 105, 94)
    private val pageColor = Color.rgb(243, 246, 242)
    private lateinit var root: LinearLayout
    private val listeners = mutableListOf<ListenerRegistration>()
    private var back: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val user = store.auth.currentUser
        if (user == null) showLogin() else openAccount(user)
    }

    override fun onDestroy() {
        clearListeners()
        super.onDestroy()
    }

    @Deprecated("Uses Activity back navigation for Android 7 and later.")
    override fun onBackPressed() {
        back?.invoke() ?: super.onBackPressed()
    }

    private fun clearListeners() {
        listeners.forEach(ListenerRegistration::remove)
        listeners.clear()
    }

    private fun notifyUser(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        stroke?.let { setStroke(dp(1), it) }
    }

    private fun label(content: String, size: Float = 16f, color: Int = ink) =
        TextView(this).apply {
            text = content
            textSize = size
            setTextColor(color)
        }

    private fun title(content: String, size: Float = 32f) =
        label(content, size).apply { setTypeface(typeface, Typeface.BOLD) }

    private fun button(content: String, primary: Boolean = false, action: () -> Unit) =
        Button(this).apply {
            text = content
            isAllCaps = false
            minHeight = dp(48)
            setTextColor(if (primary) Color.WHITE else green)
            background = ripple(if (primary) green else mint, 16)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            stateListAnimator = null
            setOnClickListener { action() }
        }

    private fun ripple(color: Int, radius: Int, stroke: Int? = null) =
        RippleDrawable(ColorStateList.valueOf(0x250D3B2B), rounded(color, radius, stroke), rounded(Color.WHITE, radius))

    private fun field(hintText: String, type: Int, limit: Int) = EditText(this).apply {
        hint = hintText
        inputType = type
        filters = arrayOf(InputFilter.LengthFilter(limit))
        setTextColor(ink)
        setHintTextColor(muted)
        setPadding(dp(16), dp(12), dp(16), dp(12))
        minimumHeight = dp(52)
        background = rounded(Color.WHITE, 16, border)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        }
    }

    private fun screen(onBack: (() -> Unit)? = null): LinearLayout {
        clearListeners()
        back = onBack
        root = column().apply { setBackgroundColor(pageColor) }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime(),
            )
            view.setPadding(safe.left + dp(20), safe.top + dp(12), safe.right + dp(20), safe.bottom + dp(12))
            insets
        }
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
        return root
    }

    private fun scrolling(parent: LinearLayout): Pair<ScrollView, LinearLayout> {
        val content = column()
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }
        parent.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        return scroll to content
    }

    private fun intro(parent: LinearLayout, heading: String, text: String) {
        parent.addView(title(heading))
        parent.addView(label(text, 16f, muted).apply { setPadding(0, dp(6), 0, dp(22)) })
    }

    private fun status() = label("", 14f, muted).apply { setPadding(0, dp(8), 0, dp(8)) }

    private fun authHeading(parent: LinearLayout, heading: String, caption: String) {
        parent.addView(ImageView(this).apply {
            setImageResource(R.drawable.still_chat_mark)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { bottomMargin = dp(24) })
        parent.addView(label("Still Chat", 15f, green).apply {
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(6))
        })
        intro(parent, heading, caption)
    }

    private fun authError(error: Exception?) = when ((error as? FirebaseAuthException)?.errorCode) {
        "ERROR_EMAIL_ALREADY_IN_USE" -> "This email is already registered. Try logging in."
        "ERROR_WEAK_PASSWORD" -> "Choose a stronger password."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Try again later."
        "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
            "Check your email and password."
        else -> "Could not connect or complete the request. Try again."
    }

    private fun showLogin() = showAuth(false)

    private fun showAuth(register: Boolean) {
        val page = screen(if (register) ::showLogin else null)
        val (_, form) = scrolling(page)
        form.gravity = Gravity.CENTER_VERTICAL
        authHeading(form, if (register) "Create account" else "Welcome back",
            if (register) "Set up your profile to start chatting." else "Log in to continue your conversations.")

        val name = field("Full name", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, 60)
        val email = field("Email address", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 254)
        val password = field("Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, 256)
        val confirmation = field("Confirm password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, 256)
        if (register) form.addView(name)
        form.addView(email)
        form.addView(password)
        if (register) form.addView(confirmation)
        val feedback = status()
        val switch = button(if (register) "Back to login" else "Create an account") { showAuth(!register) }
        lateinit var submit: Button
        submit = button(if (register) "Register" else "Log in", true) {
            val address = email.text.toString().trim()
            val secret = password.text.toString()
            val displayName = name.text.toString().trim()
            val problem = when {
                register && displayName.isEmpty() -> "Enter your full name."
                address.isEmpty() -> "Enter your email address."
                !android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches() -> "Enter a valid email address."
                secret.isEmpty() -> "Enter your password."
                register && secret.length < 6 -> "Use at least 6 password characters."
                register && confirmation.text.isEmpty() -> "Confirm your password."
                register && secret != confirmation.text.toString() -> "Your passwords do not match."
                else -> null
            }
            if (problem != null) {
                notifyUser(problem)
                return@button
            }
            submit.isEnabled = false
            switch.isEnabled = false
            back = {}
            feedback.text = if (register) "Creating account…" else "Logging in…"
            val task = if (register) store.auth.createUserWithEmailAndPassword(address, secret)
                else store.auth.signInWithEmailAndPassword(address, secret)
            task.addOnCompleteListener(this) { result ->
                val user = result.resultOrNull()
                if (user == null) {
                    submit.isEnabled = true
                    switch.isEnabled = true
                    back = if (register) ::showLogin else null
                    feedback.text = ""
                    notifyUser(authError(result.exception))
                } else if (register) {
                    showProfileSetup(user, displayName, saveImmediately = true)
                } else {
                    openAccount(user)
                }
            }
        }
        form.addView(submit)
        form.addView(switch, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        form.addView(feedback)
    }

    private fun com.google.android.gms.tasks.Task<com.google.firebase.auth.AuthResult>.resultOrNull() =
        if (isSuccessful) result?.user else null

    private fun logOut() {
        store.auth.signOut()
        showLogin()
    }

    private fun openAccount(user: FirebaseUser) {
        val page = screen()
        intro(page, "Conversations", "Loading your profile…")
        page.addView(button("Log out") { logOut() })
        store.users.document(user.uid).get().addOnCompleteListener(this) { result ->
            if (root !== page || store.auth.currentUser?.uid != user.uid) return@addOnCompleteListener
            when {
                !result.isSuccessful -> {
                    notifyUser("Could not load your profile.")
                    page.addView(button("Retry", true) { openAccount(user) })
                }
                result.result.exists() -> showConversations(user.uid)
                else -> showProfileSetup(user)
            }
        }
    }

    private fun showProfileSetup(user: FirebaseUser, initialName: String = "", saveImmediately: Boolean = false) {
        val page = screen()
        val (_, form) = scrolling(page)
        form.gravity = Gravity.CENTER_VERTICAL
        authHeading(form, "Finish your profile", "Choose the name people will see in chat.")
        val name = field("Full name", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, 60)
        name.setText(initialName)
        val feedback = status()
        val logout = button("Log out") { logOut() }
        lateinit var submit: Button
        submit = button("Save profile", true) {
            val value = name.text.toString().trim()
            if (value.isEmpty()) {
                notifyUser("Enter your full name.")
                return@button
            }
            submit.isEnabled = false
            logout.isEnabled = false
            feedback.text = "Saving profile…"
            store.saveProfile(user, value).addOnCompleteListener(this) { result ->
                if (root !== page) return@addOnCompleteListener
                if (result.isSuccessful) {
                    showConversations(user.uid)
                } else {
                    feedback.text = ""
                    notifyUser("Could not save your profile. Try again.")
                    submit.isEnabled = true
                    logout.isEnabled = true
                }
            }
        }
        form.addView(name)
        form.addView(submit)
        form.addView(logout)
        form.addView(feedback)
        if (saveImmediately) submit.performClick()
    }

    private fun list(parent: LinearLayout, adapter: RecyclerView.Adapter<*>, bottom: Boolean = false) =
        RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity).apply { stackFromEnd = bottom }
            this.adapter = adapter
            clipToPadding = false
            setPadding(0, 0, 0, dp(8))
            parent.addView(this, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }

    private fun singleLine(view: TextView) = view.apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    private fun avatar(name: String, size: Int = 46) = label("", 17f, green).apply {
        text = name.take(1).uppercase()
        gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        background = rounded(mint, size)
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun showConversations(uid: String) {
        val page = screen()
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(title("Conversations", 27f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(button("Log out") { logOut() })
        page.addView(header)
        page.addView(label("Choose a person to start chatting.", 15f, muted).apply {
            setPadding(0, dp(8), 0, dp(20))
        })
        val empty = status()
        page.addView(empty)
        val retry = button("Retry") { showConversations(uid) }.apply { visibility = View.GONE }
        page.addView(retry)
        val adapter = ContactAdapter { showChat(uid, it) }
        list(page, adapter)

        var people: List<Person>? = null
        var previews: Map<String, Preview>? = null
        var failed = false

        fun fail(message: String) {
            failed = true
            notifyUser(message)
            empty.text = message
            empty.visibility = View.VISIBLE
            retry.visibility = View.VISIBLE
        }

        fun render() {
            if (failed) return
            val contacts = people
            val latest = previews
            if (contacts == null || latest == null) {
                empty.text = "Loading conversations…"
                return
            }
            val rows = contacts.map { ConversationRow(it, latest[it.id]) }
                .sortedWith(compareByDescending<ConversationRow> { it.preview?.timestamp }
                    .thenBy { it.person.name.lowercase() })
            adapter.submitList(rows)
            empty.text = "No other users yet. Register a second account to try chat."
            empty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        }

        render()
        listeners += store.directory.addSnapshotListener { snapshot, error ->
            if (root !== page) return@addSnapshotListener
            if (error != null) {
                fail("Could not load users.")
                return@addSnapshotListener
            }
            people = snapshot?.documents.orEmpty().mapNotNull { document ->
                val name = document.getString("name")
                if (document.id == uid || name == null) null else Person(document.id, name)
            }
            render()
        }
        listeners += store.listenToPreviews(uid).addSnapshotListener { snapshot, error ->
            if (root !== page) return@addSnapshotListener
            if (error != null) {
                fail("Could not load message previews.")
                return@addSnapshotListener
            }
            previews = snapshot?.documents.orEmpty().mapNotNull { document ->
                val members = document.get("members") as? List<*>
                val peer = members?.filterIsInstance<String>()?.firstOrNull { it != uid }
                val text = document.getString("lastMessage")
                if (peer == null || text == null) null else peer to Preview(text, document.messageTime())
            }.groupBy({ it.first }, { it.second }).mapValues { (_, entries) ->
                entries.maxWith(compareBy { it.timestamp })
            }
            render()
        }
    }

    private fun showChat(uid: String, peer: Person, draft: String = "") {
        val page = screen { showConversations(uid) }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(button("‹") { showConversations(uid) }.apply {
            contentDescription = "Back to conversations"
            textSize = 24f
            minWidth = dp(48)
            minimumWidth = dp(48)
        })
        val identity = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, 0, 0)
            addView(avatar(peer.name, 40))
            addView(singleLine(title(peer.name, 21f)).apply { setPadding(dp(10), 0, 0, 0) },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        header.addView(identity, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        page.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })
        val empty = status().apply { text = "Loading messages…" }
        page.addView(empty)
        val adapter = MessageAdapter(uid)
        val timeline = list(page, adapter, bottom = true)

        val composer = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val input = field("Type a message", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 2000)
        input.maxLines = 4
        input.setText(draft)
        composer.addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
        lateinit var send: Button
        send = button("Send", true) {
            val message = input.text.toString().trim()
            if (message.isEmpty()) {
                notifyUser("Type a message first.")
                return@button
            }
            input.text.clear()
            store.send(uid, peer.id, message).addOnCompleteListener(this) { result ->
                if (root !== page || result.isSuccessful) return@addOnCompleteListener
                if (input.text.isEmpty()) {
                    input.setText(message)
                    input.setSelection(message.length)
                }
                notifyUser("Message could not be sent.")
            }
        }
        composer.addView(send)
        page.addView(composer)

        val retry = button("Retry") { showChat(uid, peer, input.text.toString()) }.apply {
            visibility = View.GONE
        }
        page.addView(retry, 2)
        listeners += store.recentMessages(uid, peer.id).addSnapshotListener { snapshot, error ->
            if (root !== page) return@addSnapshotListener
            if (error != null) {
                empty.text = "Could not load messages."
                empty.visibility = View.VISIBLE
                retry.visibility = View.VISIBLE
                notifyUser("Could not load messages.")
                return@addSnapshotListener
            }
            val messages = snapshot?.documents.orEmpty().asReversed().map { document ->
                Message(document.id, document.getString("senderId").orEmpty(),
                    document.getString("text").orEmpty(), document.messageTime())
            }
            val nearBottom = adapter.itemCount == 0 || !timeline.canScrollVertically(1)
            val sentNewMessage = messages.lastOrNull()?.let { last ->
                last.senderId == uid && last.id != adapter.currentList.lastOrNull()?.id
            } ?: false
            empty.text = "Start the conversation with ${peer.name}."
            empty.visibility = if (messages.isEmpty()) View.VISIBLE else View.GONE
            adapter.submitList(messages) {
                if (messages.isNotEmpty() && (nearBottom || sentNewMessage)) {
                    timeline.scrollToPosition(messages.lastIndex)
                }
            }
        }
    }

    private inner class ContactAdapter(private val onClick: (Person) -> Unit) :
        ListAdapter<ConversationRow, ContactHolder>(diffBy { it.person.id }) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactHolder = ContactHolder()
        override fun onBindViewHolder(holder: ContactHolder, position: Int) {
            val row = getItem(position)
            holder.initial.text = row.person.name.take(1).uppercase()
            holder.name.text = row.person.name
            holder.preview.text = row.preview?.text ?: "Start a conversation"
            holder.time.text = row.preview?.timestamp?.toDate()?.let { previewTime(it) }.orEmpty()
            holder.itemView.setOnClickListener { onClick(row.person) }
        }
    }

    private fun previewTime(date: java.util.Date): String =
        if (android.text.format.DateUtils.isToday(date.time)) {
            DateFormat.getTimeInstance(DateFormat.SHORT).format(date)
        } else {
            DateFormat.getDateInstance(DateFormat.SHORT).format(date)
        }

    private inner class ContactHolder : RecyclerView.ViewHolder(LinearLayout(this@MainActivity)) {
        val initial = avatar("")
        val name = singleLine(title("", 16f))
        val preview = singleLine(label("", 14f, muted))
        val time = label("", 12f, muted)

        init {
            val container = itemView as LinearLayout
            container.gravity = Gravity.CENTER_VERTICAL
            container.background = ripple(Color.WHITE, 20, border)
            container.setPadding(dp(13), dp(13), dp(13), dp(13))
            container.minimumHeight = dp(75)
            container.layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                bottomMargin = dp(9)
            }
            val body = column().apply {
                setPadding(dp(12), 0, dp(8), 0)
                addView(name)
                addView(preview.apply { setPadding(0, dp(3), 0, 0) })
            }
            container.addView(initial)
            container.addView(body, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            container.addView(time)
        }
    }

    private inner class MessageAdapter(private val uid: String) :
        ListAdapter<Message, MessageHolder>(diffBy { it.id }) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageHolder = MessageHolder()
        override fun onBindViewHolder(holder: MessageHolder, position: Int) {
            val message = getItem(position)
            val mine = message.senderId == uid
            holder.bubble.background = rounded(if (mine) green else Color.WHITE, 17, if (mine) null else border)
            holder.body.setTextColor(if (mine) Color.WHITE else ink)
            holder.time.setTextColor(if (mine) mint else muted)
            holder.body.text = message.text
            holder.time.text = message.timestamp?.toDate()?.let { previewTime(it) } ?: "Sending…"
            holder.bubble.layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT,
                if (mine) Gravity.END else Gravity.START)
        }
    }

    private inner class MessageHolder : RecyclerView.ViewHolder(FrameLayout(this@MainActivity)) {
        val body = label("", 16f).apply {
            maxWidth = (resources.displayMetrics.widthPixels * .65f).toInt()
        }
        val time = label("", 12f).apply { setPadding(0, dp(4), 0, 0) }
        val bubble = column().apply {
            setPadding(dp(13), dp(8), dp(13), dp(8))
            addView(body)
            addView(time)
        }

        init {
            itemView.layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
            (itemView as FrameLayout).addView(bubble)
        }
    }

    private fun <T : Any> diffBy(id: (T) -> String) = object : DiffUtil.ItemCallback<T>() {
        override fun areItemsTheSame(oldItem: T, newItem: T) = id(oldItem) == id(newItem)
        override fun areContentsTheSame(oldItem: T, newItem: T) = oldItem == newItem
    }
}
