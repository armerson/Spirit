package com.quitter.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.color.DynamicColors
import com.quitter.app.databinding.ActivityPauseBinding
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import kotlin.math.ceil

/**
 * A quiet moment before a tempting app: a verse, a short wait, and the choice to
 * turn back or continue. It never names the app or the struggle.
 */
class PauseActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPauseBinding
    private var countdown: CountDownTimer? = null
    private var remainingMillis = WAIT_MILLIS
    private var visible = false

    /** The app being opened, or null for a preview from Spirit's settings. */
    private val app: String?
        get() = intent.getStringExtra(EXTRA_APP)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withQuitterLocale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(savedInstanceState)
        binding = ActivityPauseBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.turnBack.setOnClickListener { turnBack() }
        binding.continueToApp.setOnClickListener { continueToApp() }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = turnBack()
            },
        )
        startOver()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val sameMoment = visible && intent.getStringExtra(EXTRA_APP) == app
        setIntent(intent)
        if (!sameMoment) startOver()
    }

    override fun onStart() {
        super.onStart()
        visible = true
    }

    override fun onStop() {
        visible = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        startCountdown()
    }

    override fun onPause() {
        countdown?.cancel()
        super.onPause()
    }

    private fun startOver() {
        remainingMillis = WAIT_MILLIS
        showVerse()
    }

    private fun startCountdown() {
        countdown?.cancel()
        binding.continueToApp.isEnabled = false
        countdown = object : CountDownTimer(remainingMillis, 200) {
            override fun onTick(millisUntilFinished: Long) {
                remainingMillis = millisUntilFinished
                val seconds = ceil(millisUntilFinished / 1000.0).toInt()
                binding.continueToApp.text = getString(R.string.pause_continue_in, seconds)
            }

            override fun onFinish() {
                remainingMillis = 0
                binding.continueToApp.setText(R.string.pause_continue)
                binding.continueToApp.isEnabled = true
            }
        }.start()
    }

    private fun turnBack() {
        if (app != null) {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        finishAndRemoveTask()
    }

    private fun continueToApp() {
        app?.let(PauseService.gate::grantPass)
        finishAndRemoveTask()
    }

    private fun showVerse() {
        val verse = temptationVerses().randomOrNull()
        val visibility = if (verse == null) View.GONE else View.VISIBLE
        binding.verse.visibility = visibility
        binding.reference.visibility = visibility
        if (verse == null) return
        binding.verse.text = verse.first
        binding.reference.text = getString(R.string.pause_reference, verse.second)
    }

    /** Text and reference of each bundled verse about temptation. */
    private fun temptationVerses(): List<Pair<String, String>> = try {
        val raw = assets.open("flutter_assets/assets/verses.json").bufferedReader()
            .use { it.readText() }
        val verses = JSONObject(raw).getJSONArray("verses")
        (0 until verses.length()).map(verses::getJSONObject).filter { verse ->
            val themes = verse.optJSONArray("themes")
            themes != null && (0 until themes.length()).any {
                themes.getString(it) == "temptation"
            }
        }.map { it.getString("text") to it.getString("reference") }
    } catch (_: IOException) {
        emptyList()
    } catch (_: JSONException) {
        emptyList()
    }

    companion object {
        private const val EXTRA_APP = "app"
        private const val WAIT_MILLIS = 10_000L

        fun intent(context: Context, app: String?): Intent =
            Intent(context, PauseActivity::class.java)
                .putExtra(EXTRA_APP, app)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
