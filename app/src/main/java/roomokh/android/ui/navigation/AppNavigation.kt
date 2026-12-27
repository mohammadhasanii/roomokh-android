package roomokh.android.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import roomokh.android.di.AppContainer
import roomokh.android.ui.dashboard.DashboardScreen
import roomokh.android.ui.dashboard.DashboardViewModel
import roomokh.android.ui.login.LoginScreen
import roomokh.android.ui.login.LoginViewModel
import roomokh.android.ui.otp.OtpScreen
import roomokh.android.ui.otp.OtpViewModel
import roomokh.android.ui.speed.SpeedTestScreen
import roomokh.android.ui.speed.SpeedTestViewModel

private object Routes {
    const val LOGIN = "login"
    const val OTP = "otp"
    const val DASHBOARD = "dashboard"
    const val SPEED = "speed/{plan}"

    /** Zero means the plan speed is unknown. */
    fun speed(planMbps: Int?) = "speed/${planMbps ?: 0}"
}

/**
 * Login -> OTP -> service dashboard.
 *
 * The same repositories (and therefore the same HTTP session) are shared by
 * every screen.
 */
@Composable
fun RoomokhApp(container: AppContainer, authenticated: Boolean) {
    val navController = rememberNavController()
    val factory = remember(container) { AppViewModelFactory(container) }

    val start = remember { if (authenticated) Routes.DASHBOARD else Routes.LOGIN }

    NavHost(navController = navController, startDestination = start) {
        composable(Routes.LOGIN) {
            val viewModel: LoginViewModel = viewModel(factory = factory)
            LoginScreen(
                viewModel = viewModel,
                onOtpRequested = { navController.navigate(Routes.OTP) },
                onAlreadyLoggedIn = {
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.OTP) {
            val viewModel: OtpViewModel = viewModel(factory = factory)
            OtpScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onVerified = {
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.DASHBOARD) {
            val viewModel: DashboardViewModel = viewModel(factory = factory)
            DashboardScreen(
                viewModel = viewModel,
                lastSpeed = remember(it) { container.speedStore.load() },
                onSpeedTest = { plan -> navController.navigate(Routes.speed(plan)) },
                onSignedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.DASHBOARD) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.SPEED) { entry ->
            val viewModel: SpeedTestViewModel = viewModel(factory = factory)
            SpeedTestScreen(
                viewModel = viewModel,
                planMbps = entry.arguments?.getString("plan")?.toIntOrNull()?.takeIf { it > 0 },
                onBack = { navController.popBackStack() },
            )
        }
    }
}

/** Minimal manual factory so the ViewModels can receive the shared dependencies. */
private class AppViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(LoginViewModel::class.java) ->
            LoginViewModel(
                container.authRepository,
                container.sessionManager,
                container.captchaReader,
                container.phoneStore,
            ) as T

        modelClass.isAssignableFrom(OtpViewModel::class.java) ->
            OtpViewModel(container.authRepository) as T

        modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
            DashboardViewModel(
                container.serviceRepository,
                container.authRepository,
                container.sessionManager,
            ) as T

        modelClass.isAssignableFrom(SpeedTestViewModel::class.java) ->
            SpeedTestViewModel(container.speedEngine, container.speedStore) as T

        else -> error("Unknown ViewModel class: ${modelClass.name}")
    }
}
