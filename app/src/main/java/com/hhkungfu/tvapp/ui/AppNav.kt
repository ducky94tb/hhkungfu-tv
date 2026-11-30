package com.hhkungfu.tvapp.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hhkungfu.tvapp.data.source.HhkSource
import com.hhkungfu.tvapp.ui.detail.DetailScreen
import com.hhkungfu.tvapp.ui.home.HomeScreen
import com.hhkungfu.tvapp.ui.search.SearchScreen

object Routes {
    const val HOME = "home"
    const val SEARCH = "search/{source}"
    const val DETAIL = "detail/{source}/{slug}"
    /** HHKungfu embed player (PlayerScreen). */
    const val PLAYER = "player/{slug}/{postId}/{sv}/{ep}"
    /** Native/embed player for sources that expose servers (Motchill). */
    const val WATCH = "watch/{source}/{slug}/{sv}/{ep}"
    fun search(source: String) = "search/${Uri.encode(source)}"
    fun detail(source: String, slug: String) = "detail/${Uri.encode(source)}/${Uri.encode(slug)}"
    fun player(slug: String, postId: Int, sv: Int, ep: String) = "player/${Uri.encode(slug)}/$postId/$sv/${Uri.encode(ep)}"
    fun watch(source: String, slug: String, sv: Int, ep: String) =
        "watch/${Uri.encode(source)}/${Uri.encode(slug)}/$sv/${Uri.encode(ep)}"
}

@Composable
fun AppNav(
    versionName: String,
    onCheckUpdate: () -> Unit,
    playerScreen: @Composable (slug: String, postId: Int, sv: Int, ep: String, onExit: () -> Unit) -> Unit,
    watchScreen: @Composable (source: String, slug: String, sv: Int, ep: String, onExit: () -> Unit) -> Unit,
) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenMovie = { nav.navigate(Routes.detail(it.source, it.slug)) },
                onOpenSearch = { nav.navigate(Routes.search(it)) },
                versionName = versionName,
                onCheckUpdate = onCheckUpdate,
            )
        }
        composable(Routes.SEARCH, arguments = listOf(navArgument("source") { type = NavType.StringType })) { entry ->
            SearchScreen(
                sourceId = entry.arguments!!.getString("source")!!,
                onOpenMovie = { nav.navigate(Routes.detail(it.source, it.slug)) },
            )
        }
        composable(
            Routes.DETAIL,
            arguments = listOf(navArgument("source") { type = NavType.StringType }, navArgument("slug") { type = NavType.StringType }),
        ) { entry ->
            val source = entry.arguments!!.getString("source")!!
            DetailScreen(
                sourceId = source,
                slug = entry.arguments!!.getString("slug")!!,
                onPlay = { slug, postId, sv, ep ->
                    nav.navigate(
                        if (source == HhkSource.ID) Routes.player(slug, postId, sv, ep) else Routes.watch(source, slug, sv, ep)
                    )
                },
            )
        }
        composable(
            Routes.PLAYER,
            arguments = listOf(
                navArgument("slug") { type = NavType.StringType },
                navArgument("postId") { type = NavType.IntType },
                navArgument("sv") { type = NavType.IntType },
                navArgument("ep") { type = NavType.StringType },
            ),
        ) { entry ->
            val a = entry.arguments!!
            playerScreen(a.getString("slug")!!, a.getInt("postId"), a.getInt("sv"), a.getString("ep")!!) { nav.popBackStack() }
        }
        composable(
            Routes.WATCH,
            arguments = listOf(
                navArgument("source") { type = NavType.StringType },
                navArgument("slug") { type = NavType.StringType },
                navArgument("sv") { type = NavType.IntType },
                navArgument("ep") { type = NavType.StringType },
            ),
        ) { entry ->
            val a = entry.arguments!!
            watchScreen(a.getString("source")!!, a.getString("slug")!!, a.getInt("sv"), a.getString("ep")!!) { nav.popBackStack() }
        }
    }
}
