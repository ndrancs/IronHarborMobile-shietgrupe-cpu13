//! What the world's producers leave for the world, and the world's
//! application of it: the anims' follow-ups
//! ([`crate::sim::anim_class::AnimFollowUp`], held by the `AnimStore`) and
//! the discoveries' ([`DiscoveryFollowUp`], held by
//! [`DiscoveryFollowUps`]).

use std::collections::VecDeque;

use crate::rules::ruleset::RuleSet;
use crate::sim::anim_class::AnimFollowUp;
use crate::sim::intern::InternedId;

use super::{FrameEffects, Simulation};
use crate::sim::anim_class::AnimStore;
use crate::sim::entity_store::EntityStore;

/// What a new discovery leaves for the world when its caller is the sight
/// walk's cell notification, a Foot's cell entry or a Foot's Place_Down
/// ([`super::lifecycle::leave_techno_discovery`]); a caller holding the
/// whole world runs it at once ([`Simulation::discover_techno`]). gamemd
/// runs both inside DiscoveredBy (`TechnoClass 0x006F4960`, Building
/// `0x0044D5D0`).
/// Sim-scale deviation: left, it runs after the turn, frame step, House,
/// command dispatch or load step that made the discovery, never in a later
/// frame. What the discovery decides (its bits, Ambush's Hunt, the power
/// invalidation, Ares's recheck, House `+0x1F4`, the built type, whether the
/// building opens) it decides at once, except after a due Tag event, which
/// gamemd reads after the Tag's callbacks.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub(crate) enum DiscoveryFollowUp {
    /// Tag event 4 (`0x006F4A03..0x006F4A18`), which the object's Tag or a
    /// listening module was due, then the rest of the discovery as gamemd
    /// reads it after the Tag's callbacks: Ares's recheck, House `+0x1F4` and
    /// the Building tail.
    TagEvent { id: u64, viewer: InternedId },
    /// The Grand_Opening (`0x00445F80`) the Building tail admitted, with
    /// ScenarioInit as it stood at the discovery.
    GrandOpening {
        id: u64,
        scenario_initialization: bool,
    },
}

impl DiscoveryFollowUp {
    /// Whether one the world held to the end of its producer still applies
    /// when the world comes to it ([`Simulation::apply_world_follow_ups`]).
    /// A Tag event fires for an object still stored, even one that died
    /// since its discovery (residual: there its "discovered" event follows
    /// its death's). A Grand_Opening runs only for a building still alive on
    /// the map. Residual: gamemd opened it at the discovery, before its Limbo
    /// took the opening back; that Limbo revokes the type's self-heal whether
    /// or not the building opened (`0x004459AE`). Opening it after its Limbo
    /// would leave its house the self-heal for good and start the opening
    /// anims of a building off the map. One run at once, or after its own
    /// Tag event, does not ask: gamemd's Building tail (`0x0044D5D0`) opens a
    /// building its Tag event destroyed.
    fn still_applies(self, entities: &EntityStore) -> bool {
        match self {
            Self::TagEvent { id, .. } => entities.contains(id),
            Self::GrandOpening { id, .. } => entities
                .get(id)
                .is_some_and(|entity| entity.is_object_alive() && !entity.in_limbo()),
        }
    }
}

/// The discoveries' follow-ups waiting for the world ([`DiscoveryFollowUp`]),
/// in the order they were left. Never saved, compared or hashed: the world
/// applies them in the frame that left them.
#[derive(Debug, Clone, Default)]
pub(crate) struct DiscoveryFollowUps(Vec<DiscoveryFollowUp>);

impl DiscoveryFollowUps {
    /// Leave `follow_up` for the world.
    pub(crate) fn push(&mut self, follow_up: DiscoveryFollowUp) {
        self.0.push(follow_up);
    }

    /// Whether any waits.
    #[inline]
    pub(crate) fn is_empty(&self) -> bool {
        self.0.is_empty()
    }

    /// Drain every waiting one, in order, keeping this store's allocation
    /// for the next world update.
    pub(crate) fn drain(&mut self) -> std::vec::Drain<'_, DiscoveryFollowUp> {
        self.0.drain(..)
    }
}

/// A follow-up of either store, in the applier's order.
enum WorldFollowUp {
    Anim(AnimFollowUp),
    Discovery(DiscoveryFollowUp),
}

/// Whether anything waits for [`Self::apply_world_follow_ups`].
#[inline]
pub(crate) fn has_world_follow_ups(
    anims: &AnimStore,
    discovery_follow_ups: &crate::sim::world::DiscoveryFollowUps,
) -> bool {
    anims.has_follow_ups() || !discovery_follow_ups.is_empty()
}

/// Append what the anims and discoveries left, the anims' first: one store
/// does not see the other's order. Draining in place preserves both owners'
/// buffers, and the caller reuses `pending` while applying nested follow-ups.
fn queue_world_follow_ups(
    anim_store: &mut AnimStore,
    discovery_follow_ups: &mut crate::sim::world::DiscoveryFollowUps,
    pending: &mut VecDeque<WorldFollowUp>,
) {
    pending.extend(anim_store.drain_follow_ups().map(WorldFollowUp::Anim));
    pending.extend(discovery_follow_ups.drain().map(WorldFollowUp::Discovery));
}

/// Prepend newly emitted follow-ups before older pending work, preserving the
/// anim-first order that `queue_world_follow_ups` uses when appending them.
fn prepend_world_follow_ups(
    anim_store: &mut AnimStore,
    discovery_follow_ups: &mut crate::sim::world::DiscoveryFollowUps,
    pending: &mut VecDeque<WorldFollowUp>,
) {
    for follow_up in discovery_follow_ups.drain().rev() {
        pending.push_front(WorldFollowUp::Discovery(follow_up));
    }
    for follow_up in anim_store.drain_follow_ups().rev() {
        pending.push_front(WorldFollowUp::Anim(follow_up));
    }
}

impl Simulation {
    /// Apply what the anims and discoveries left for the world, the anims'
    /// first (sim-scale deviation: gamemd runs each where it was made, so a
    /// discovery's tail and an anim's can come in the other order). What
    /// applying one leaves applies right after it and before the next, as
    /// gamemd nests it in that one's call; there it runs mid-call, here after
    /// the call (sim-scale deviation).
    pub(crate) fn apply_world_follow_ups(
        &mut self,
        rules: &RuleSet,
        frame_effects: &mut FrameEffects<'_>,
    ) {
        let mut pending = VecDeque::new();
        queue_world_follow_ups(
            &mut self.substrate.anims,
            &mut self.substrate.discovery_follow_ups,
            &mut pending,
        );
        while let Some(follow_up) = pending.pop_front() {
            match follow_up {
                WorldFollowUp::Anim(follow_up) => {
                    self.apply_anim_follow_up(follow_up, rules, frame_effects)
                }
                WorldFollowUp::Discovery(follow_up) => {
                    if follow_up.still_applies(&self.substrate.entities) {
                        self.apply_discovery_follow_up(follow_up, rules, frame_effects)
                    }
                }
            }
            prepend_world_follow_ups(
                &mut self.substrate.anims,
                &mut self.substrate.discovery_follow_ups,
                &mut pending,
            );
        }
    }
}

#[cfg(all(test, tests_sim_world_c_o))]
mod tests {
    use super::*;

    #[test]
    fn draining_discoveries_retains_the_store_buffer() {
        let mut follow_ups = DiscoveryFollowUps::default();
        let follow_up = DiscoveryFollowUp::TagEvent {
            id: 3,
            viewer: InternedId::from_index(2),
        };
        follow_ups.push(follow_up);
        let capacity = follow_ups.0.capacity();

        assert_eq!(follow_ups.drain().collect::<Vec<_>>(), [follow_up]);
        assert_eq!(follow_ups.0.capacity(), capacity);
    }

    #[test]
    fn prepending_nested_work_keeps_anim_then_discovery_order() {
        let mut anims = AnimStore::default();
        anims.push_follow_up(AnimFollowUp::RetireSmudge(1));
        anims.push_follow_up(AnimFollowUp::RetireSmudge(2));
        let mut discoveries = DiscoveryFollowUps::default();
        discoveries.push(DiscoveryFollowUp::TagEvent {
            id: 3,
            viewer: InternedId::from_index(4),
        });
        discoveries.push(DiscoveryFollowUp::TagEvent {
            id: 5,
            viewer: InternedId::from_index(6),
        });
        let mut pending = VecDeque::from([WorldFollowUp::Anim(AnimFollowUp::RetireSmudge(7))]);

        prepend_world_follow_ups(&mut anims, &mut discoveries, &mut pending);

        assert!(matches!(
            pending.pop_front(),
            Some(WorldFollowUp::Anim(AnimFollowUp::RetireSmudge(1)))
        ));
        assert!(matches!(
            pending.pop_front(),
            Some(WorldFollowUp::Anim(AnimFollowUp::RetireSmudge(2)))
        ));
        assert!(matches!(
            pending.pop_front(),
            Some(WorldFollowUp::Discovery(DiscoveryFollowUp::TagEvent {
                id: 3,
                ..
            }))
        ));
        assert!(matches!(
            pending.pop_front(),
            Some(WorldFollowUp::Discovery(DiscoveryFollowUp::TagEvent {
                id: 5,
                ..
            }))
        ));
        assert!(matches!(
            pending.pop_front(),
            Some(WorldFollowUp::Anim(AnimFollowUp::RetireSmudge(7)))
        ));
        assert!(pending.is_empty());
    }
}
