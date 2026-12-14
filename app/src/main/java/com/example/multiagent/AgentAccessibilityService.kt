package com.example.multiagent

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class SafeActionResult {
  data class Denied(val reason: String) : SafeActionResult()
  data class Executed(val action: SafeAction, val succeeded: Boolean) : SafeActionResult()
}

/**
 * Least-privilege AccessibilityService that tracks the current foreground package
 * and executes guarded global navigation actions (Back, Home, Notifications, Stop).
 */
class AgentAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    serviceRef = WeakReference(this)
    _isConnected.value = true
    val initialPackage = runCatching { rootInActiveWindow?.packageName?.toString()?.trim() }.getOrNull()
    if (!initialPackage.isNullOrEmpty()) {
      _currentPackage.value = initialPackage
    }
    AuditLogger.log(
      source = "AccessibilityService",
      message = "Connected (pkg=${initialPackage ?: "pending"}).",
      severity = AuditSeverity.SUCCESS,
    )
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    val eventType = event.eventType
    if (
      eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
        eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
    ) {
      val pkg = event.packageName?.toString()?.trim()
      if (!pkg.isNullOrEmpty() && pkg != _currentPackage.value) {
        _currentPackage.value = pkg
        AuditLogger.log(
          source = "PackageTracker",
          message = "Foreground package -> $pkg",
          severity = AuditSeverity.INFO,
        )
      }
    }
  }

  override fun onInterrupt() {
    AuditLogger.log(
      source = "AccessibilityService",
      message = "Accessibility service interrupted by system.",
      severity = AuditSeverity.CRITICAL,
    )
  }

  override fun onUnbind(intent: Intent?): Boolean {
    _isConnected.value = false
    if (serviceRef.get() === this) {
      serviceRef.clear()
    }
    AuditLogger.log(
      source = "AccessibilityService",
      message = "Accessibility service disconnected.",
      severity = AuditSeverity.INFO,
    )
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    super.onDestroy()
    if (serviceRef.get() === this) {
      _isConnected.value = false
      serviceRef.clear()
    }
  }

  fun performSafeAction(action: SafeAction): SafeActionResult {
    val activePackage = _currentPackage.value
    val decision = ActionGuard.shared.evaluate(action, activePackage)
    if (decision is GuardDecision.Denied) {
      return SafeActionResult.Denied(decision.reason)
    }

    if (action == SafeAction.STOP) {
      ActionGuard.shared.engageKillSwitch("Stop action invoked")
      AuditLogger.log(
        source = "AccessibilityService",
        message = "Executed STOP: kill switch engaged.",
        severity = AuditSeverity.CRITICAL,
      )
      return SafeActionResult.Executed(action, succeeded = true)
    }

    val globalActionCode =
      when (action) {
        SafeAction.BACK -> GLOBAL_ACTION_BACK
        SafeAction.HOME -> GLOBAL_ACTION_HOME
        SafeAction.NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
        SafeAction.STOP -> return SafeActionResult.Executed(action, succeeded = true)
      }

    val executed = performGlobalAction(globalActionCode)
    if (executed) {
      AuditLogger.log(
        source = "AccessibilityService",
        message = "Executed ${action.displayName} (pkg=${activePackage ?: "unknown"}).",
        severity = AuditSeverity.SUCCESS,
      )
    } else {
      AuditLogger.log(
        source = "AccessibilityService",
        message = "System rejected ${action.displayName} global action.",
        severity = AuditSeverity.BLOCKED,
      )
    }
    return SafeActionResult.Executed(action, succeeded = executed)
  }

  fun typeIntoFocusedInput(text: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
    val args =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
      }
    return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
  }

  fun clickNodeByText(label: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val nodes = root.findAccessibilityNodeInfosByText(label) ?: return false
    for (node in nodes) {
      var target: AccessibilityNodeInfo? = node
      while (target != null) {
        if (target.isClickable && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
          return true
        }
        target = target.parent
      }
    }
    return false
  }

  companion object {
    @Volatile private var serviceRef: WeakReference<AgentAccessibilityService> = WeakReference(null)

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _currentPackage = MutableStateFlow<String?>(null)
    val currentPackage: StateFlow<String?> = _currentPackage.asStateFlow()

    fun getInstance(): AgentAccessibilityService? = serviceRef.get()
  }
}
