//! Gameplay actions submitted by Android's floating HUD.

use std::sync::Mutex;
use std::sync::atomic::{AtomicBool, Ordering};

// Android activity callbacks run outside the frame loop and cannot reach an
// AppState receiver, so this bounded bridge is intentionally process-wide.
static QUEUE: Mutex<Vec<(i32, bool)>> = Mutex::new(Vec::new());
static EXTERNAL_HUD: AtomicBool = AtomicBool::new(false);

pub fn set_external_hud(enabled: bool) {
    EXTERNAL_HUD.store(enabled, Ordering::Release);
}

pub(crate) fn external_hud_active() -> bool {
    EXTERNAL_HUD.load(Ordering::Acquire)
}

pub(crate) fn gestures(
    screen: &crate::ui::game_screen::GameScreen,
    in_game_menu_open: bool,
) -> bool {
    external_hud_active()
        && screen == &crate::ui::game_screen::GameScreen::InGame
        && !in_game_menu_open
}

/// Queue a C1..C10 tap/hold. Returns `None` if the queue cannot accept it.
pub fn push_control_group(group: i32, held: bool) -> Option<bool> {
    let mut queue = QUEUE.lock().ok()?;
    if queue.len() >= 64 {
        return None;
    }
    let wake = queue.is_empty();
    queue.push((group, held));
    Some(wake)
}

pub(crate) fn take_control_groups() -> Vec<(i32, bool)> {
    QUEUE
        .lock()
        .map(|mut queue| std::mem::take(&mut *queue))
        .unwrap_or_default()
}
