package com.haitech.find

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.rememberNavController
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.theme.FinDTheme
import com.haitech.find.core.navigation.RootNavGraph
import com.haitech.find.core.security.AppLockOverlay
import com.haitech.find.features.auth.domain.contract.AuthRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FinDTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    var toastData by remember { mutableStateOf<ToastData?>(null) }
                    val currentUser by authRepository.observeCurrentUser().collectAsState(initial = null)
                    var unlocked by remember { mutableStateOf(false) }

                    // Reset trạng thái mở khóa khi phiên đăng nhập thay đổi
                    LaunchedEffect(currentUser?.uid) { unlocked = false }

                    Box(modifier = Modifier.fillMaxSize()) {
                        val navController = rememberNavController()
                        RootNavGraph(navController = navController)

                        // Toast Host overlay — hiển thị Toast trên cùng
                        FinDToastHost(
                            toastData = toastData,
                            onDismiss = { toastData = null },
                        )

                        // App Lock: chỉ khóa khi đã đăng nhập và chưa mở khóa phiên này
                        AppLockOverlay(
                            visible = currentUser != null && !unlocked,
                            onUnlocked = { unlocked = true },
                        )
                    }
                }
            }
        }
    }
}
