package com.example.multiagent.access

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource

data class ControlledAppItem(
  val id: String,
  val label: String,
  val packageName: String,
  val isAllowed: Boolean,
)

object KnownAppsCatalog {
  val defaultApps =
    listOf(
      ControlledAppItem("imo", "IMO", "com.imo.android.imoim", isAllowed = false),
      ControlledAppItem("messenger", "Messenger", "com.facebook.orca", isAllowed = false),
      ControlledAppItem("whatsapp", "WhatsApp", "com.whatsapp", isAllowed = false),
    )
}

class AppAccessRegistry {
  private val allowedPackages = mutableSetOf<String>()

  fun setAppAllowed(packageName: String, allowed: Boolean) {
    if (allowed) allowedPackages.add(packageName) else allowedPackages.remove(packageName)
  }

  fun isAllowed(packageName: String): Boolean = allowedPackages.contains(packageName)

  fun getAllowedPackages(): Set<String> = allowedPackages.toSet()
}

class ScreenAutomationController(
  private val context: Context,
  private val registry: AppAccessRegistry,
  private val actionGuard: ActionGuard,
) {
  fun openAllowedApp(packageName: String): GuardDecision {
    if (!registry.isAllowed(packageName)) {
      return GuardDecision.Block("Access not granted for app: $packageName")
    }

    val request =
      AgentActionRequest(
        type = AgentActionType.OPEN_APP,
        source = InputSource.USER_DIRECT,
        target = packageName,
        summary = "Open allowed app $packageName",
      )
    val decision = actionGuard.evaluate(request)
    if (decision is GuardDecision.Allow) {
      val launchIntent =
        context.packageManager.getLaunchIntentForPackage(packageName)
          ?: return GuardDecision.Block("App not installed: $packageName")
      launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(launchIntent)
    }
    return decision
  }

  fun typeInActiveField(
    service: AccessibilityService,
    packageName: String,
    text: String,
  ): GuardDecision {
    if (!registry.isAllowed(packageName)) {
      return GuardDecision.Block("Cannot type; access not granted for $packageName")
    }

    val request =
      AgentActionRequest(
        type = AgentActionType.TYPE_TEXT,
        source = InputSource.USER_DIRECT,
        target = packageName,
        summary = "Type text in $packageName: $text",
        requiresConfirmation = true,
      )
    val decision = actionGuard.evaluate(request)
    if (decision is GuardDecision.Allow) {
      return performSetTextOnActiveWindow(service, text)
    }
    return decision
  }

  fun performApprovedTypeInActiveField(
    service: AccessibilityService,
    packageName: String,
    text: String,
  ): GuardDecision {
    if (!registry.isAllowed(packageName)) {
      return GuardDecision.Block("Cannot type; access not granted for $packageName")
    }
    return performSetTextOnActiveWindow(service, text)
  }

  fun clickByText(
    service: AccessibilityService,
    packageName: String,
    buttonOrLabelText: String,
  ): GuardDecision {
    if (!registry.isAllowed(packageName)) {
      return GuardDecision.Block("Cannot click; access not granted for $packageName")
    }

    val request =
      AgentActionRequest(
        type = AgentActionType.CLICK_UI,
        source = InputSource.USER_DIRECT,
        target = "$packageName:$buttonOrLabelText",
        summary = "Click '$buttonOrLabelText' in $packageName",
      )
    val decision = actionGuard.evaluate(request)
    if (decision is GuardDecision.Allow) {
      val root =
        service.rootInActiveWindow ?: return GuardDecision.Block("Active window unavailable")
      val matches = root.findAccessibilityNodeInfosByText(buttonOrLabelText)
      val clickable = matches?.firstOrNull { it.isClickable } ?: matches?.firstOrNull()
      if (clickable != null) {
        clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
      } else {
        return GuardDecision.Block("UI element '$buttonOrLabelText' not found")
      }
    }
    return decision
  }

  private fun performSetTextOnActiveWindow(
    service: AccessibilityService,
    text: String,
  ): GuardDecision {
    val root = service.rootInActiveWindow ?: return GuardDecision.Block("Active window unavailable")
    val targetNode =
      findEditableNode(root) ?: return GuardDecision.Block("No editable text field found on screen")
    val args =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
      }
    val ok = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    return if (ok) GuardDecision.Allow else GuardDecision.Block("Failed to insert text on screen")
  }

  private fun findEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    if (node.isEditable && node.isFocusable) return node
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      val found = findEditableNode(child)
      if (found != null) return found
    }
    return null
  }
}
