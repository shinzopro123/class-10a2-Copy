package com.zzenith.class10a2

import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val SUPABASE_URL = "https://jblvxgkfxsyxudtkhbce.supabase.co"
private const val SUPABASE_KEY = "sb_publishable_tRznRHqQpFi-r4DhQmAIEw_G5niMnLl"
private val Bg = Color(0xFF090C14)
private val Panel = Color(0xFF141A28)
private val Blue = Color(0xFF55B8F2)
private val Purple = Color(0xFF9274F6)
private val Muted = Color(0xFF9AA8BE)

data class ClassPost(val id: String, val userId: String, val name: String, val content: String, val createdAt: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Class10A2App() }
    }
}

private fun request(path: String, method: String = "GET", token: String? = null, body: JSONObject? = null, prefer: String? = null): String {
    val connection = (URL("$SUPABASE_URL$path").openConnection() as HttpURLConnection)
    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("apikey", SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer ${token ?: SUPABASE_KEY}")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")
        if (prefer != null) connection.setRequestProperty("Prefer", prefer)
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            val message = try { JSONObject(response).optString("message", response) } catch (_: Exception) { response }
            throw Exception(if (message.isBlank()) "HTTP $code" else message)
        }
        return response
    } finally { connection.disconnect() }
}

private suspend fun authRequest(path: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
    JSONObject(request(path, "POST", body = body))
}

private suspend fun loadPosts(token: String): List<ClassPost> = withContext(Dispatchers.IO) {
    val raw = request("/rest/v1/posts?select=id,user_id,content,created_at&order=created_at.desc&limit=50", token = token)
    val arr = JSONArray(raw)
    val ids = linkedSetOf<String>()
    for (i in 0 until arr.length()) ids.add(arr.getJSONObject(i).optString("user_id"))
    val names = mutableMapOf<String, String>()
    if (ids.isNotEmpty()) {
        val inValue = ids.joinToString(",")
        val encoded = URLEncoder.encode("in.($inValue)", "UTF-8")
        val profiles = JSONArray(request("/rest/v1/profiles?select=user_id,display_name&user_id=$encoded", token = token))
        for (i in 0 until profiles.length()) {
            val p = profiles.getJSONObject(i)
            names[p.optString("user_id")] = p.optString("display_name").ifBlank { "Thành viên 10A2" }
        }
    }
    buildList {
        for (i in 0 until arr.length()) {
            val p = arr.getJSONObject(i)
            val uid = p.optString("user_id")
            add(ClassPost(p.optString("id"), uid, names[uid] ?: "Thành viên 10A2", p.optString("content"), p.optString("created_at")))
        }
    }
}

@Composable
private fun Class10A2App() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("class10a2", android.content.Context.MODE_PRIVATE) }
    var accessToken by remember { mutableStateOf(prefs.getString("access_token", null)) }
    var userId by remember { mutableStateOf(prefs.getString("user_id", null)) }
    var email by remember { mutableStateOf(prefs.getString("email", "") ?: "") }
    var displayName by remember { mutableStateOf(prefs.getString("display_name", "") ?: "") }
    var selected by remember { mutableStateOf("Trang chủ") }
    var loginEmail by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signupName by remember { mutableStateOf("") }
    var isSignup by remember { mutableStateOf(false) }
    var postText by remember { mutableStateOf("") }
    var posts by remember { mutableStateOf<List<ClassPost>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var captchaToken by remember { mutableStateOf("") }
    var captchaWebView by remember { mutableStateOf<WebView?>(null) }
    val scope = rememberCoroutineScope()

    fun saveSession(session: JSONObject) {
        val user = session.optJSONObject("user") ?: JSONObject()
        accessToken = session.optString("access_token").takeIf { it.isNotBlank() }
        userId = user.optString("id").takeIf { it.isNotBlank() }
        email = user.optString("email")
        displayName = user.optJSONObject("user_metadata")?.optString("display_name").orEmpty().ifBlank { email.substringBefore("@") }
        prefs.edit().putString("access_token", accessToken).putString("user_id", userId)
            .putString("email", email).putString("display_name", displayName)
            .putString("refresh_token", session.optString("refresh_token")).apply()
    }

    fun refreshFeed() {
        val token = accessToken ?: return
        scope.launch {
            busy = true
            status = "Đang tải bảng tin…"
            try {
                posts = loadPosts(token)
                status = if (posts.isEmpty()) "Chưa có bài viết nào. Hãy đăng bài đầu tiên!" else ""
            } catch (e: Exception) { status = "Lỗi tải bảng tin: ${e.message}" }
            busy = false
        }
    }

    LaunchedEffect(accessToken) { if (accessToken != null) refreshFeed() }

    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Blue, secondary = Purple, onBackground = Color.White, onSurface = Color.White)) {
        if (accessToken == null || userId == null) {
            AuthScreen(
                email = loginEmail, onEmail = { loginEmail = it },
                password = password, onPassword = { password = it },
                name = signupName, onName = { signupName = it },
                signup = isSignup, onToggle = { isSignup = !isSignup; status = "" },
                status = status, busy = busy, captchaToken = captchaToken,
                onCaptchaToken = { captchaToken = it },
                onWebViewCreated = { captchaWebView = it },
                onCaptchaReset = { captchaToken = ""; captchaWebView?.evaluateJavascript("window.resetCaptcha && window.resetCaptcha()", null) },
                onSubmit = { verifiedToken ->
                    if (loginEmail.isBlank() || password.length < 6 || (isSignup && signupName.isBlank())) {
                        status = "Nhập email, mật khẩu (ít nhất 6 ký tự)" + if (isSignup) " và tên hiển thị." else "."
                    } else if (verifiedToken.isBlank()) {
                        status = "Hãy hoàn tất xác minh Cloudflare trước khi tiếp tục."
                    } else scope.launch {
                        busy = true; status = "Đang kết nối Supabase…"
                        try {
                            val payload = JSONObject().put("email", loginEmail.trim()).put("password", password)
                                .put("gotrue_meta_security", JSONObject().put("captcha_token", verifiedToken))
                            val result = if (isSignup) {
                                payload.put("data", JSONObject().put("display_name", signupName.trim()))
                                authRequest("/auth/v1/signup", payload)
                            } else authRequest("/auth/v1/token?grant_type=password", payload)
                            if (result.has("access_token")) {
                                saveSession(result)
                                status = "Đăng nhập thành công."
                            } else {
                                status = if (isSignup) "Đã gửi yêu cầu đăng ký. Nếu Supabase yêu cầu xác nhận email, hãy mở email để xác nhận rồi đăng nhập." else "Chưa nhận được phiên đăng nhập."
                            }
                        } catch (e: Exception) { status = e.message ?: "Có lỗi xảy ra." }
                        captchaToken = ""
                        captchaWebView?.evaluateJavascript("window.resetCaptcha && window.resetCaptcha()", null)
                        busy = false
                    }
                }
            )
        } else {
            Scaffold(
                containerColor = Bg,
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF101522)) {
                        listOf("Trang chủ" to Icons.Default.Home, "Cộng đồng" to Icons.Default.DynamicFeed, "Tin nhắn" to Icons.Default.Chat, "Cá nhân" to Icons.Default.Person).forEach { (label, icon) ->
                            NavigationBarItem(selected = selected == label, onClick = { selected = label }, icon = { Icon(icon, contentDescription = label) }, label = { Text(label, fontSize = 10.sp) })
                        }
                    }
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF111A2C), Bg, Bg))).padding(padding),
                    contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("10A2  •  ZZENITH", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(when (selected) { "Cộng đồng" -> "Bảng tin lớp"; "Tin nhắn" -> "Tin nhắn"; "Cá nhân" -> "Tài khoản"; else -> "Cộng đồng 10A2" }, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Icon(Icons.Default.Wifi, contentDescription = "Online", tint = Color(0xFF51D6A2))
                        }
                    }
                    when (selected) {
                        "Trang chủ", "Cộng đồng" -> {
                            item {
                                Text("Xin chào, ${displayName.ifBlank { email.substringBefore("@") }}!", color = Muted)
                                OutlinedTextField(value = postText, onValueChange = { postText = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Bạn muốn chia sẻ điều gì với lớp?") }, minLines = 3, colors = fieldColors())
                                Button(onClick = {
                                    val content = postText.trim()
                                    if (content.isBlank()) status = "Hãy nhập nội dung bài viết."
                                    else scope.launch {
                                        busy = true; status = "Đang đăng bài…"
                                        try {
                                            val body = JSONObject().put("user_id", userId).put("content", content)
                                            withContext(Dispatchers.IO) { request("/rest/v1/posts", "POST", accessToken, body, "return=minimal") }
                                            postText = ""; status = "Đã đăng bài thành công."; refreshFeed()
                                        } catch (e: Exception) { status = "Không đăng được: ${e.message}" }
                                        busy = false
                                    }
                                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Send, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Đăng bài")
                                }
                            }
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("BÀI VIẾT MỚI NHẤT", color = Blue, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { refreshFeed() }) { Text("Làm mới") }
                                }
                                if (status.isNotBlank()) Text(status, color = Muted, fontSize = 12.sp)
                            }
                            items(posts, key = { it.id }) { post ->
                                Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(post.name, color = Blue, fontWeight = FontWeight.Bold)
                                    Text(post.content, color = Color.White, fontSize = 14.sp)
                                    Text(post.createdAt.replace("T", " ").take(16), color = Muted, fontSize = 10.sp)
                                }
                            }
                        }
                        "Tin nhắn" -> item {
                            InfoPanel("Tin nhắn riêng", "Phần nhắn tin chưa được tích hợp vào APK. Tài khoản và dữ liệu vẫn dùng chung Supabase với website.")
                        }
                        else -> item {
                            InfoPanel("Tài khoản của bạn", "Tên: $displayName\nEmail: $email")
                            Button(onClick = {
                                prefs.edit().clear().apply()
                                accessToken = null; userId = null; posts = emptyList()
                                selected = "Trang chủ"
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8E3448))) {
                                Icon(Icons.Default.Logout, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Đăng xuất")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthScreen(
    email: String, onEmail: (String) -> Unit, password: String, onPassword: (String) -> Unit,
    name: String, onName: (String) -> Unit, signup: Boolean, onToggle: () -> Unit,
    status: String, busy: Boolean, captchaToken: String,
    onCaptchaToken: (String) -> Unit, onCaptchaReset: () -> Unit, onWebViewCreated: (WebView) -> Unit,
    onSubmit: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF172746), Bg))).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("10A2", color = Blue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(if (signup) "Tạo tài khoản" else "Chào mừng trở lại", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
        Text("Cộng đồng lớp 10A2", color = Muted)
        Spacer(Modifier.height(22.dp))
        if (signup) OutlinedTextField(value = name, onValueChange = onName, modifier = Modifier.fillMaxWidth(), label = { Text("Tên hiển thị") }, singleLine = true, colors = fieldColors())
        OutlinedTextField(value = email, onValueChange = onEmail, modifier = Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true, colors = fieldColors())
        OutlinedTextField(value = password, onValueChange = onPassword, modifier = Modifier.fillMaxWidth(), label = { Text("Mật khẩu") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), colors = fieldColors())
        Spacer(Modifier.height(10.dp))
        Text("XÁC MINH BẢO MẬT", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(104.dp).background(Panel, RoundedCornerShape(10.dp)),
            factory = { ctx ->
                WebView(ctx).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    addJavascriptInterface(object {
                        @JavascriptInterface fun onToken(token: String) { Handler(Looper.getMainLooper()).post { onCaptchaToken(token) } }
                        @JavascriptInterface fun onExpired() { Handler(Looper.getMainLooper()).post { onCaptchaReset() } }
                    }, "AndroidCaptcha")
                    loadUrl("https://shinzopro123.github.io/class-10a2-Copy/captcha.html")
                }
            },
            update = { view -> onWebViewCreated(view) }
        )
        Text(if (captchaToken.isNotBlank()) "Đã xác minh thành công." else "Hoàn tất Cloudflare Turnstile trước khi đăng nhập.", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onSubmit(captchaToken) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Đang xử lý…" else if (signup) "Đăng ký" else "Đăng nhập") }
        TextButton(onClick = onToggle, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(if (signup) "Đã có tài khoản? Đăng nhập" else "Chưa có tài khoản? Đăng ký") }
        if (status.isNotBlank()) Text(status, color = if (status.startsWith("Lỗi") || status.contains("Không")) Color(0xFFFF9BAA) else Blue, fontSize = 12.sp)
        Text("Đăng nhập bằng tài khoản Supabase của website 10A2.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
    focusedBorderColor = Blue, unfocusedBorderColor = Muted,
    focusedLabelColor = Blue, unfocusedLabelColor = Muted,
    cursorColor = Blue
)

@Composable
private fun InfoPanel(title: String, text: String) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(16.dp)) {
        Text(title, color = Blue, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(text, color = Color.White, fontSize = 13.sp)
    }
}
