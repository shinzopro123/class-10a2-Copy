package com.zzenith.class10a2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF090C14)
private val Panel = Color(0xFF141A28)
private val Blue = Color(0xFF55B8F2)
private val Purple = Color(0xFF9274F6)
private val Muted = Color(0xFF9AA8BE)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Class10A2App() }
    }
}

@Composable
private fun Class10A2App() {
    var selected by remember { mutableStateOf("Trang chủ") }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Blue,
        secondary = Purple, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF101522)) {
                    val tabs = listOf(
                        "Trang chủ" to Icons.Default.Home,
                        "Cộng đồng" to Icons.Default.DynamicFeed,
                        "Tin nhắn" to Icons.Default.Chat,
                        "Cá nhân" to Icons.Default.Person
                    )
                    tabs.forEach { (name, icon) ->
                        NavigationBarItem(
                            selected = selected == name,
                            onClick = { selected = name },
                            icon = { Icon(icon, contentDescription = name) },
                            label = { Text(name, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Blue,
                                indicatorColor = Blue.copy(alpha = .14f),
                                unselectedIconColor = Muted,
                                selectedTextColor = Blue,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xFF111A2C), Bg, Bg))
                ).padding(padding),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(46.dp).background(
                                Brush.linearGradient(listOf(Blue, Purple)),
                                RoundedCornerShape(14.dp)
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("10", color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("10A2", fontSize = 23.sp, fontWeight = FontWeight.Black, color = Color.White)
                            Text("CLASS COMMUNITY  •  ZZENITH", fontSize = 9.sp, color = Muted, letterSpacing = 1.2.sp)
                        }
                        Icon(Icons.Default.Wifi, contentDescription = "Online", tint = Color(0xFF51D6A2))
                    }
                }
                item {
                    Box(
                        Modifier.fillMaxWidth().background(
                            Brush.linearGradient(listOf(Color(0xFF1C3860), Color(0xFF30234F))),
                            RoundedCornerShape(22.dp)
                        ).padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("CHÀO MỪNG ĐẾN VỚI", color = Color(0xFFB8DFFF), fontSize = 10.sp, letterSpacing = 2.sp)
                            Text("CỘNG ĐỒNG 10A2", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Kết nối lớp học. Chia sẻ khoảnh khắc. Cùng nhau tiến bộ.", color = Color(0xFFD4DDF0), fontSize = 12.sp)
                            Text("Giáo viên chủ nhiệm: Trần Thị Phương Thảo", color = Color(0xFFB8DFFF), fontSize = 11.sp)
                        }
                    }
                }
                item {
                    Text(selected.uppercase(), color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FeatureCard(Icons.Default.DynamicFeed, "Bảng tin lớp", "Bài đăng, hình ảnh và hoạt động của thành viên")
                        FeatureCard(Icons.Default.Forum, "Tin nhắn", "Trò chuyện và kết nối với bạn cùng lớp")
                        FeatureCard(Icons.Default.SmartToy, "Trợ lý AI", "Hỗ trợ học tập và giải bài tập")
                        FeatureCard(Icons.Default.Collections, "Thư viện ảnh", "Lưu giữ những khoảnh khắc của 10A2")
                        FeatureCard(Icons.Default.Leaderboard, "Bảng xếp hạng", "Cùng nhau tham gia và đóng góp")
                    }
                }
                item {
                    Text(
                        "PHIÊN BẢN ĐẦU TIÊN • ĐANG PHÁT TRIỂN",
                        color = Muted, fontSize = 9.sp, letterSpacing = 1.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp))
            .clickable { }.padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).background(Blue.copy(alpha = .12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = Blue) }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Muted)
    }
}
