package com.claudecodeplus.ui.models

import com.claudecodeplus.sdk.types.PermissionMode as SdkPermissionMode

val PermissionMode.sortOrder: Int
    get() = when (this) {
        PermissionMode.DEFAULT -> 0
        PermissionMode.ACCEPT -> 1
        PermissionMode.PLAN -> 2
        PermissionMode.BYPASS -> 3
        PermissionMode.SANDBOX -> 4
    }

val PermissionMode.sdkMode: SdkPermissionMode
    get() = when (this) {
        PermissionMode.DEFAULT -> SdkPermissionMode.DEFAULT
        PermissionMode.ACCEPT -> SdkPermissionMode.ACCEPT_EDITS
        PermissionMode.PLAN -> SdkPermissionMode.PLAN
        PermissionMode.BYPASS -> SdkPermissionMode.BYPASS_PERMISSIONS
        PermissionMode.SANDBOX -> SdkPermissionMode.SANDBOX_BASH
    }
