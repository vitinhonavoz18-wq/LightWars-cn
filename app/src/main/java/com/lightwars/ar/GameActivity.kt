package com.lightwars.ar

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.lightwars.ar.databinding.ActivityGameBinding
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class GameActivity : AppCompatActivity(), NearbyManager.Listener {

    private enum class State { WAITING, COUNTDOWN, PLAYING, OVER }

    private lateinit var binding: ActivityGameBinding
    private lateinit var nearby: NearbyManager
    private lateinit var feedback: Feedback
    private lateinit var analysisExecutor: ExecutorService
    private var analyzer: PoseAnalyzer? = null
    private var camera: Camera? = null

    private val main = Handler(Looper.getMainLooper())
    private var state = State.WAITING

    private val myHealth = Health()
    private var enemyHp = GameRules.MAX_HP
    private var peerName = ""

    private var currentLock = LockType.NONE
    private var lockTime = 0L
    private var lastFire = 0L
    private var lastFlash = -GameRules.FLASH_COOLDOWN_MS
    private var localWantsRematch = false
    private var remoteWantsRematch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (!Permissions.allGranted(this)) {
            Toast.makeText(this, R.string.permissions_denied, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        feedback = Feedback(this)
        analysisExecutor = Executors.newSingleThreadExecutor()

        val isHost = intent.getBooleanExtra(EXTRA_HOST, true)
        val myName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        binding.myLabel.text = getString(R.string.you_label, Message.sanitize(myName))
        binding.enemyLabel.text = getString(R.string.enemy_waiting)

        binding.fireButton.setOnClickListener { fire() }
        binding.flashButton.setOnClickListener { flash() }
        binding.rematchButton.setOnClickListener { requestRematch() }
        binding.exitButton.setOnClickListener { finish() }

        renderHealth()
        startCamera()

        nearby = NearbyManager(this, myName, this)
        if (isHost) nearby.host() else nearby.join()
        main.post(cooldownTicker)
    }

    // ---------------- Câmera ----------------

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            // Pré-visualização e análise no mesmo formato 4:3: o centro da tela = centro da imagem analisada.
            val selector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build()
            val preview = Preview.Builder().setResolutionSelector(selector).build()
                .also { it.setSurfaceProvider(binding.preview.surfaceProvider) }
            val poseAnalyzer = PoseAnalyzer { lock, w, h -> onLock(lock, w, h) }
            analyzer = poseAnalyzer
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(selector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(analysisExecutor, poseAnalyzer) }
            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (e: Exception) {
                Log.e(TAG, "Falha ao iniciar câmera", e)
                Toast.makeText(this, R.string.camera_error, Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onLock(result: LockResult, w: Int, h: Int) {
        if (isFinishing || isDestroyed) return
        currentLock = result.type
        lockTime = SystemClock.elapsedRealtime()
        binding.overlay.update(result, w, h)
    }

    private fun activeLock(): LockType =
        if (SystemClock.elapsedRealtime() - lockTime <= GameRules.LOCK_STALE_MS) currentLock else LockType.NONE

    // ---------------- Ações do jogador ----------------

    private fun fire() {
        if (state != State.PLAYING) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastFire < GameRules.FIRE_COOLDOWN_MS) return
        lastFire = now
        feedback.shoot()
        flashView(binding.muzzleFlash, 0.35f, 120)

        when (val lock = activeLock()) {
            LockType.NONE -> showCenter(getString(R.string.miss), 400)
            else -> {
                val head = lock == LockType.HEAD
                nearby.send(Message.Hit(GameRules.damageFor(lock), head))
                binding.overlay.showHitMarker()
                feedback.hitConfirmed(head)
                showCenter(getString(if (head) R.string.headshot else R.string.hit), 500)
            }
        }
    }

    private fun flash() {
        if (state != State.PLAYING) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastFlash < GameRules.FLASH_COOLDOWN_MS) return
        lastFlash = now
        feedback.flash()
        camera?.cameraControl?.enableTorch(true)
        main.postDelayed({ camera?.cameraControl?.enableTorch(false) }, 300)
        if (activeLock() != LockType.NONE) {
            nearby.send(Message.Flash)
            showCenter(getString(R.string.flash_hit), 600)
        } else {
            showCenter(getString(R.string.miss), 400)
        }
    }

    private fun requestRematch() {
        localWantsRematch = true
        nearby.send(Message.Rematch)
        binding.rematchButton.isEnabled = false
        binding.overText.text = getString(R.string.waiting_rematch)
        maybeRestart()
    }

    private fun maybeRestart() {
        if (localWantsRematch && remoteWantsRematch) {
            localWantsRematch = false
            remoteWantsRematch = false
            startCountdown()
        }
    }

    // ---------------- Fluxo da partida ----------------

    private fun startCountdown() {
        myHealth.reset()
        enemyHp = GameRules.MAX_HP
        lastFlash = -GameRules.FLASH_COOLDOWN_MS
        renderHealth()
        binding.gameOverPanel.visibility = View.GONE
        binding.rematchButton.isEnabled = true
        state = State.COUNTDOWN
        countdownStep(GameRules.COUNTDOWN_SECONDS)
    }

    private fun countdownStep(n: Int) {
        if (state != State.COUNTDOWN) return
        if (n == 0) {
            state = State.PLAYING
            showCenter(getString(R.string.fight), 700)
            binding.status.text = ""
            return
        }
        feedback.countdown()
        binding.centerText.text = n.toString()
        binding.centerText.alpha = 1f
        main.postDelayed({ countdownStep(n - 1) }, 1000)
    }

    private fun endGame(won: Boolean) {
        if (state == State.OVER) return
        state = State.OVER
        binding.overTitle.text = getString(if (won) R.string.victory else R.string.defeat)
        binding.overTitle.setTextColor(
            ContextCompat.getColor(this, if (won) R.color.lock_head else R.color.damage)
        )
        binding.overText.text = getString(R.string.over_score, myHealth.hp, enemyHp)
        binding.gameOverPanel.visibility = View.VISIBLE
        feedback.vibrate(if (won) 120 else 500)
    }

    // ---------------- Rede ----------------

    override fun onStatus(text: String) = runOnUiThread {
        if (state == State.WAITING) binding.status.text = text
    }

    override fun onConnected(peerName: String) = runOnUiThread {
        this.peerName = Message.sanitize(peerName)
        binding.enemyLabel.text = this.peerName
        binding.status.text = getString(R.string.status_connected, this.peerName)
        startCountdown()
    }

    override fun onDisconnected() = runOnUiThread {
        if (isFinishing) return@runOnUiThread
        state = State.WAITING
        AlertDialog.Builder(this)
            .setTitle(R.string.disconnected_title)
            .setMessage(R.string.disconnected_msg)
            .setCancelable(false)
            .setPositiveButton(R.string.back) { _, _ -> finish() }
            .show()
    }

    override fun onMessage(message: Message) = runOnUiThread {
        when (message) {
            is Message.Hello -> Unit
            is Message.Hit -> onHit(message)
            Message.Flash -> if (state == State.PLAYING) onBlinded()
            is Message.HealthUpdate -> {
                enemyHp = message.hp
                renderHealth()
            }
            Message.Defeated -> {
                enemyHp = 0
                renderHealth()
                endGame(won = true)
            }
            Message.Rematch -> {
                remoteWantsRematch = true
                if (state == State.OVER && !localWantsRematch) {
                    binding.overText.text = getString(R.string.peer_wants_rematch, peerName)
                }
                maybeRestart()
            }
        }
    }

    private fun onHit(hit: Message.Hit) {
        if (state != State.PLAYING) return
        val hp = myHealth.takeDamage(hit.damage)
        nearby.send(Message.HealthUpdate(hp))
        renderHealth()
        feedback.vibrate(if (hit.headshot) 250 else 120)
        flashView(binding.damageFlash, if (hit.headshot) 0.6f else 0.4f, 350)
        if (myHealth.isDead) {
            nearby.send(Message.Defeated)
            endGame(won = false)
        }
    }

    private fun onBlinded() {
        feedback.vibrate(80)
        binding.blindOverlay.animate().cancel()
        binding.blindOverlay.alpha = 1f
        binding.blindOverlay.animate().alpha(0f)
            .setStartDelay(GameRules.BLIND_DURATION_MS / 2)
            .setDuration(GameRules.BLIND_DURATION_MS / 2)
            .start()
    }

    // ---------------- Interface ----------------

    private fun renderHealth() {
        binding.myHp.progress = myHealth.hp
        binding.myHpText.text = myHealth.hp.toString()
        binding.enemyHp.progress = enemyHp
        binding.enemyHpText.text = enemyHp.toString()
    }

    private fun showCenter(text: String, durationMs: Long) {
        binding.centerText.animate().cancel()
        binding.centerText.text = text
        binding.centerText.alpha = 1f
        binding.centerText.animate().alpha(0f).setStartDelay(durationMs).setDuration(250).start()
    }

    private fun flashView(view: View, peak: Float, durationMs: Long) {
        view.animate().cancel()
        view.alpha = peak
        view.animate().alpha(0f).setDuration(durationMs).start()
    }

    private val cooldownTicker = object : Runnable {
        override fun run() {
            val left = GameRules.FLASH_COOLDOWN_MS - (SystemClock.elapsedRealtime() - lastFlash)
            val ready = left <= 0
            binding.flashButton.isEnabled = ready && state == State.PLAYING
            binding.flashButton.text =
                if (ready) getString(R.string.flash) else getString(R.string.flash_cooldown, (left + 999) / 1000)
            binding.fireButton.isEnabled = state == State.PLAYING
            main.postDelayed(this, 200)
        }
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        if (::nearby.isInitialized) nearby.stop()
        analyzer?.close()
        if (::analysisExecutor.isInitialized) analysisExecutor.shutdown()
        if (::feedback.isInitialized) feedback.release()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "GameActivity"
        const val EXTRA_HOST = "host"
        const val EXTRA_NAME = "name"
    }
}
