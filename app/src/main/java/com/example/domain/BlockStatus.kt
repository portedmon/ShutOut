package com.example.domain

enum class BlockStatus {
    OFF,       // 制限なし (dailyLimitMinutes == -1)
    ACTIVE,    // 制限中 (dailyLimitMinutes >= 0, no pending loosening)
    COOLDOWN,  // 緩和・解除の猶予期間中 (pendingLimitMinutes != null)
}

enum class BlockEventType {
    ENABLED,
    LIMIT_TIGHTENED,
    LOOSEN_REQUESTED,
    COOLDOWN_CANCELLED,
    COOLDOWN_COMPLETED,
    BLOCKED,
    RELAPSE_RESET,
}
