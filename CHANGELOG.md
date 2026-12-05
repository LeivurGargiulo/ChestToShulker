# Changelog

## 0.5.1
- The unload button (empty full shulkers into an open chest) moved to StashRange, which is about moving items between your inventory and containers. Nothing else changes.

## 0.5.0
- New unload button on open chests, double chests and barrels: empties up to 2 full shulker boxes from your inventory into the open container, instantly. Whatever does not fit stays in its shulker. Hidden by default: turn it on in LeivurUI, "Screen buttons" (without LeivurUI it is always shown).

## 0.3.0
- New server options `enabled` and `disabledDimensions`.
- New operator commands `/chesttoshulker show|get|set|reload`; changes apply without a restart (categories included).
- A config file that cannot be parsed is no longer silently replaced by defaults: the error is logged and the previous settings are kept.
- Fix: a shulker's "used" state and the group key no longer update when an insert moved nothing.
- Requests from dead or spectating players are ignored.

## 0.2.0
- Panel and options screens rebuilt on a responsive layout (shrinks on small GUI scales), with a keyboard-friendly dropdown (Up/Down/Enter), tooltips on every control and section labels.
- Live filter validation (unknown items, invalid ids/tags, too many entries), a status line with live progress, and Start/Stop enabled only when they make sense.
- The inventory button is now an icon instead of the letter S.
- Screen titles and texts all go through the translation files (English and Spanish).
- Unit tests for the layout and the filter check.
