package com.texagon.smsforwarder.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.texagon.smsforwarder.R
import com.texagon.smsforwarder.data.SettingsStore
import com.texagon.smsforwarder.databinding.ActivityMainBinding
import com.texagon.smsforwarder.service.ForwardingService

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var settings: SettingsStore

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        settings = SettingsStore(this)

        binding.destNumbers.setText(settings.destinationNumbersText)
        binding.ntfyUrl.setText(settings.ntfyUrl)
        binding.ntfyToken.setText(settings.ntfyToken)
        binding.toggleSms.isChecked = settings.forwardSmsEnabled
        binding.toggleNtfy.isChecked = settings.forwardNtfyEnabled
        binding.toggleEnabled.isChecked = settings.enabled

        binding.btnSave.setOnClickListener { save() }
        binding.btnPermissions.setOnClickListener { requestRequiredPermissions() }
        binding.btnBattery.setOnClickListener { openBatteryOptimizationSettings() }

        binding.toggleEnabled.setOnCheckedChangeListener { _, checked ->
            settings.enabled = checked
            if (checked) ForwardingService.start(this) else ForwardingService.stop(this)
            renderConfigSummary()
        }

        // Live summary updates as the user edits, before they hit Save.
        val refresh = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = renderConfigSummary()
        }
        binding.destNumbers.addTextChangedListener(refresh)
        binding.ntfyUrl.addTextChangedListener(refresh)
        binding.ntfyToken.addTextChangedListener(refresh)
        binding.toggleSms.setOnCheckedChangeListener { _, _ -> renderConfigSummary() }
        binding.toggleNtfy.setOnCheckedChangeListener { _, _ -> renderConfigSummary() }

        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun save() {
        settings.destinationNumbersText = binding.destNumbers.text?.toString().orEmpty()
        settings.ntfyUrl = binding.ntfyUrl.text?.toString()?.trim().orEmpty()
        settings.ntfyToken = binding.ntfyToken.text?.toString()?.trim().orEmpty()
        settings.forwardSmsEnabled = binding.toggleSms.isChecked
        settings.forwardNtfyEnabled = binding.toggleNtfy.isChecked
        if (settings.enabled) ForwardingService.start(this)
        // Normalize the destination field with what was actually saved.
        binding.destNumbers.setText(settings.destinationNumbersText)
        renderConfigSummary()
    }

    private fun requestRequiredPermissions() {
        val needed = buildList {
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.SEND_SMS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        if (needed.isNotEmpty()) permissionRequest.launch(needed)
    }

    private fun openBatteryOptimizationSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
            )
        } catch (_: Throwable) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun render() {
        val perms = listOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS
        ).all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

        binding.permissionStatus.text =
            if (perms) getString(R.string.perms_granted) else getString(R.string.perms_missing)

        val dotRes = when {
            !perms -> R.drawable.dot_danger
            settings.enabled -> R.drawable.dot_success
            else -> R.drawable.dot_warning
        }
        binding.statusDot.setBackgroundResource(dotRes)

        renderConfigSummary()
    }

    /**
     * Snapshot of the *currently typed* values (not necessarily the persisted ones).
     * We mask the ntfy token. Numbers are joined comma-separated for compactness.
     */
    private fun renderConfigSummary() {
        val typedNumbersText = binding.destNumbers.text?.toString().orEmpty()
        val typedNumbers = typedNumbersText
            .split('\n', ',', ';')
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val ntfyUrl = binding.ntfyUrl.text?.toString()?.trim().orEmpty()
        val token = binding.ntfyToken.text?.toString().orEmpty()

        val maskedToken = when {
            token.isBlank() -> "(none)"
            token.length <= 6 -> "•".repeat(token.length)
            else -> token.take(3) + "•".repeat(token.length - 6) + token.takeLast(3)
        }

        val savedDiffersFromTyped =
            typedNumbers.toSet() != settings.destinationNumbers.toSet() ||
                ntfyUrl != settings.ntfyUrl ||
                token != settings.ntfyToken ||
                binding.toggleSms.isChecked != settings.forwardSmsEnabled ||
                binding.toggleNtfy.isChecked != settings.forwardNtfyEnabled

        val sb = StringBuilder()
        sb.append("Master       : ").append(if (settings.enabled) "ON" else "off").append('\n')
        sb.append("SMS sink     : ").append(if (binding.toggleSms.isChecked) "on" else "off").append('\n')
        if (typedNumbers.isEmpty()) {
            sb.append("  recipients : (none)\n")
        } else {
            sb.append("  recipients : ").append(typedNumbers.size).append('\n')
            typedNumbers.forEach { sb.append("    • ").append(it).append('\n') }
        }
        sb.append("ntfy sink    : ").append(if (binding.toggleNtfy.isChecked) "on" else "off").append('\n')
        sb.append("  url        : ").append(ntfyUrl.ifBlank { "(none)" }).append('\n')
        sb.append("  token      : ").append(maskedToken).append('\n')
        if (savedDiffersFromTyped) {
            sb.append('\n').append("⚠ unsaved changes — tap Save")
        }
        binding.configSummary.text = sb.toString()
    }
}
