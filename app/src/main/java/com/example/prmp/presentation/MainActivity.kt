package com.example.prmp.presentation

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.prmp.R
import com.example.prmp.domain.model.Operation
import com.example.prmp.domain.usecase.CalculateUseCase
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.os.Vibrator
import android.os.VibratorManager
import android.content.Context
import android.os.Build
import android.os.VibrationEffect

import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationCompat


import android.hardware.camera2.CameraManager

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.example.prmp.data.ThemeRepository
import com.example.prmp.domain.model.ThemeSettings

import com.example.prmp.data.HistoryRepository
import com.example.prmp.domain.model.HistoryEntry

import androidx.appcompat.app.AlertDialog

import com.example.prmp.data.AuthManager
import android.widget.EditText

import androidx.biometric.BiometricPrompt
class MainActivity : AppCompatActivity() {

    companion object {
        private const val CAMERA_PERMISSION_CODE = 100
        private const val NOTIFICATION_PERMISSION_CODE = 1001
    }

    private lateinit var themeRepository: ThemeRepository
    private lateinit var historyRepository: HistoryRepository

    private lateinit var authManager: AuthManager
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "calculator_channel",
                "Калькулятор",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Уведомления от калькулятора"
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_CODE)
        }
    }

    private fun showNaughtyNotification() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                checkNotificationPermission()
                return
            }
        }


        val builder = NotificationCompat.Builder(this, "calculator_channel")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Калькулятор")
            .setContentText("Не лезь, оно тебе не надо")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(1, builder.build())
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    NOTIFICATION_PERMISSION_CODE
                )
            } else {
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == NOTIFICATION_PERMISSION_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Разрешение на уведомления получено", Toast.LENGTH_SHORT).show()
                showNaughtyNotification()
            } else {
                Toast.makeText(this, "Без разрешения уведомления не будут показываться", Toast.LENGTH_LONG).show()
            }
        }

    }
    private lateinit var vibrator: Vibrator
    private lateinit var tvDisplay: TextView

    private var operand1: Double = 0.0
    private var operand2: Double = 0.0
    private var currentOperation: Operation? = null
    private var isNewOperation = true
    private var lastResult: Double? = null

    private val calculateUseCase = CalculateUseCase()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        themeRepository = ThemeRepository()

        lifecycleScope.launch {
            val theme = themeRepository.getTheme()
            theme?.let { applyTheme(it) }
        }

        authManager = AuthManager(this)

        if (!authManager.isPinSet()) {
            showPinSetupDialog()
        }

        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        tvDisplay = findViewById(R.id.tvDisplay)

        tvDisplay.setOnClickListener {
            lifecycleScope.launch {
                val newTheme = ThemeSettings(
                    statusBarColor = 0xFFFF0000.toInt(),
                    buttonColor = 0xFF00FF00.toInt()
                )
                themeRepository.saveTheme(newTheme)
                applyTheme(newTheme)
                Toast.makeText(this@MainActivity, "Тема сохранена в облако", Toast.LENGTH_SHORT).show()
            }
        }

        setupNumberButtons()
        setupOperationButtons()
        setupSpecialButtons()

        checkCameraPermission()
        createNotificationChannel()
        checkNotificationPermission()

        historyRepository = HistoryRepository()

    }

    private fun applyTheme(theme: ThemeSettings) {
        window?.apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                statusBarColor = theme.statusBarColor
            }
        }

        findViewById<Button>(R.id.btnEquals).setBackgroundColor(theme.buttonColor)
    }
    private fun setupNumberButtons() {
        val numberIds = listOf(
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9
        )
        numberIds.forEach { id ->
            findViewById<Button>(id).setOnClickListener {
                onNumberClick(it as Button)
            }
        }
    }

    private fun setupOperationButtons() {
        findViewById<Button>(R.id.btnPlus).setOnClickListener { onOperationClick(Operation.ADD) }
        findViewById<Button>(R.id.btnMinus).setOnClickListener { onOperationClick(Operation.SUBTRACT) }
        findViewById<Button>(R.id.btnMultiply).setOnClickListener { onOperationClick(Operation.MULTIPLY) }
        findViewById<Button>(R.id.btnDivide).setOnClickListener { onOperationClick(Operation.DIVIDE) }

        findViewById<Button>(R.id.btnEquals).setOnClickListener { onEqualsClick() }
    }

    private fun setupSpecialButtons() {
        findViewById<Button>(R.id.btnClear).setOnClickListener {
            clearAll()
        }

        findViewById<Button>(R.id.btnPlusMinus).setOnClickListener {
            toggleSign()
        }

        findViewById<Button>(R.id.btnDot).setOnClickListener {
            addDecimalPoint()
        }

        findViewById<Button>(R.id.btnLeftParen).setOnClickListener {
            showNaughtyNotification()        }
        findViewById<Button>(R.id.btnRightParen).setOnClickListener {
            Toast.makeText(this, "Скобки пока не поддерживаются", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnPercent).setOnClickListener {
            showNaughtyNotification()        }

        findViewById<Button>(R.id.btnChangePin).setOnClickListener {

            val oldPinEdit = EditText(this)
            AlertDialog.Builder(this)
                .setTitle("Смена PIN")
                .setMessage("Введите старый PIN")
                .setView(oldPinEdit)
                .setPositiveButton("Далее") { _, _ ->
                    if (authManager.validatePin(oldPinEdit.text.toString())) {

                        val newPinEdit = EditText(this)
                        AlertDialog.Builder(this)
                            .setTitle("Новый PIN")
                            .setMessage("Введите новый PIN (минимум 4 символа)")
                            .setView(newPinEdit)
                            .setPositiveButton("Сохранить") { _, _ ->
                                val newPin = newPinEdit.text.toString()
                                if (newPin.length >= 4) {
                                    authManager.savePin(newPin)
                                    Toast.makeText(this, "PIN изменен", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(this, "PIN слишком короткий", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .setNegativeButton("Отмена", null)
                            .show()
                    } else {
                        Toast.makeText(this, "Неверный старый PIN", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        findViewById<Button>(R.id.btnHistory).setOnClickListener {
            showPinInputDialog()
        }
    }

    private fun showPinSetupDialog() {
        val editText = EditText(this)
        AlertDialog.Builder(this)
            .setTitle("Установите PIN-код")
            .setMessage("Придумайте PIN для доступа к истории")
            .setView(editText)
            .setPositiveButton("OK") { _, _ ->
                val pin = editText.text.toString()
                if (pin.length >= 4) {
                    authManager.savePin(pin)
                    Toast.makeText(this, "PIN установлен", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "PIN должен быть не менее 4 символов", Toast.LENGTH_SHORT).show()
                    showPinSetupDialog() // Повтор
                }
            }
            .setCancelable(false)
            .show()
    }

    private fun showPinInputDialog() {
        val editText = EditText(this)
        editText.inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD

        val dialog = AlertDialog.Builder(this)
            .setTitle("Введите PIN")
            .setMessage("Введите PIN для доступа к истории")
            .setView(editText)
            .setPositiveButton("OK", null)
            .setNegativeButton("Отмена") { _, _ ->

            }
            .create()


        dialog.setOnShowListener {
            val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            button.setOnClickListener {
                val pin = editText.text.toString()
                if (authManager.validatePin(pin)) {

                    dialog.dismiss()
                    lifecycleScope.launch {
                        val history = historyRepository.getAllEntries()
                        showHistoryDialog(history)
                    }
                } else {

                    Toast.makeText(this, "Неверный PIN", Toast.LENGTH_SHORT).show()
                    editText.text.clear()
                }
            }
        }


        if (authManager.isBiometricAvailable()) {
            dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "Биометрия") { _, _ ->
                showBiometricPrompt()
            }
        }

        dialog.show()
    }

    private fun showBiometricPrompt() {
        val prompt = authManager.getBiometricPrompt(
            title = "Биометрическая аутентификация",
            subtitle = "Используйте отпечаток пальца для доступа к истории",
            onSuccess = {

                lifecycleScope.launch {
                    val history = historyRepository.getAllEntries()
                    showHistoryDialog(history)
                }
            },
            onError = { error ->
                Toast.makeText(this, "Ошибка биометрии: $error", Toast.LENGTH_SHORT).show()

                showPinInputDialog()
            },
            onCancel = {

                showPinInputDialog()
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Биометрическая аутентификация")
            .setSubtitle("Подтвердите личность для просмотра истории")
            .setDescription("Используйте отпечаток пальца")
            .setNegativeButtonText("Отмена")
            .build()

        prompt.authenticate(promptInfo)
    }

    private fun showHistoryDialog(history: List<HistoryEntry>) {
        val historyText = history.joinToString("\n") { "${it.expression} = ${it.result}" }
        AlertDialog.Builder(this)
            .setTitle("История")
            .setMessage(if (historyText.isNotEmpty()) historyText else "История пуста")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun onNumberClick(button: Button) {
        val digit = button.text.toString()
        val currentText = tvDisplay.text.toString()

        if (isNewOperation) {

            tvDisplay.text = digit
            isNewOperation = false
        } else {

            if (currentText == "0") {
                tvDisplay.text = digit
            } else {
                tvDisplay.text = currentText + digit
            }
        }

        lastResult = null
    }

    private fun onOperationClick(operation: Operation) {
        val currentText = tvDisplay.text.toString()
        if (currentText.isEmpty()) return

        val currentValue = currentText.toDoubleOrNull()
        if (currentValue == null) {
            Toast.makeText(this, "Ошибка ввода", Toast.LENGTH_SHORT).show()
            return
        }


        if (currentOperation != null && !isNewOperation) {
            operand2 = currentValue
            try {
                val result = calculateUseCase.execute(operand1, operand2, currentOperation!!)
                tvDisplay.text = formatResult(result)
                operand1 = result
                lastResult = result
            } catch (e: ArithmeticException) {
                Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show()
                clearAll()
                return
            }
        } else {

            operand1 = currentValue
        }

        currentOperation = operation
        isNewOperation = true
    }

    private fun formatOperand(value: Double): String {
        return if (value % 1 == 0.0) value.toInt().toString() else value.toString()
    }
    private fun onEqualsClick() {
        val currentText = tvDisplay.text.toString()
        if (currentText.isEmpty()) return

        val currentValue = currentText.toDoubleOrNull()
        if (currentValue == null) {
            Toast.makeText(this, "Ошибка ввода", Toast.LENGTH_SHORT).show()
            return
        }

        if (currentOperation == null) {

            return
        }


        val expression = "${formatOperand(operand1)} ${currentOperation?.symbol ?: ""} ${formatOperand(currentValue)}"

        operand2 = currentValue

        try {
            val result = calculateUseCase.execute(operand1, operand2, currentOperation!!)
            val resultString = formatResult(result)


            lifecycleScope.launch {
                val entry = HistoryEntry(
                    expression = expression,
                    result = resultString,
                    timestamp = System.currentTimeMillis()
                )
                historyRepository.addEntry(entry)
            }


            tvDisplay.text = resultString


            operand1 = result
            lastResult = result
            currentOperation = null
            isNewOperation = true


            if (resultString.contains("E") || resultString.contains("e")) {
                toggleFlashlight(true)
            } else {
                toggleFlashlight(false)
            }

        } catch (e: ArithmeticException) {
            Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(200)
            }
            clearAll()
        }
    }

    private fun clearAll() {
        tvDisplay.text = "0"
        operand1 = 0.0
        operand2 = 0.0
        currentOperation = null
        isNewOperation = true
        lastResult = null
        toggleFlashlight(false)
    }

    private fun toggleFlashlight(enable: Boolean) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            if (enable) {
                cameraManager.setTorchMode(cameraId, true)
            } else {
                cameraManager.setTorchMode(cameraId, false)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    private fun toggleSign() {
        val currentText = tvDisplay.text.toString()
        if (currentText.isEmpty() || currentText == "0") return

        val value = currentText.toDoubleOrNull()
        if (value != null) {
            tvDisplay.text = formatResult(-value)
        }
    }


    private fun addDecimalPoint() {
        val currentText = tvDisplay.text.toString()
        if (isNewOperation) {
            tvDisplay.text = "0."
            isNewOperation = false
        } else if (!currentText.contains(".")) {
            tvDisplay.text = "$currentText."
        }
    }

    private fun formatResult(result: Double): String {
        return if (result % 1 == 0.0) {
            result.toInt().toString()
        } else {
            result.toString()
        }
    }
}