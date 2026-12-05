"""One catalog for cloud registration, local controls and validation."""
from copy import deepcopy
import json
import math
from musegadget.executor import COMMAND_SPECS as _UPSTREAM
_BASE = deepcopy(_UPSTREAM)


def field(kind, description):
    return {"type": kind, "description": description}


def spec(description, required=None, optional=None, timeout=30000):
    return {"description": description, "required": required or {},
            "optional": optional or {}, "timeout_ms": timeout}


TEXT = field("string", "Text.")
NAME = field("string", "Name or identifier.")
URL = field("string", "HTTP(S) media URL or a relative workspace file path.")
SPECS = {
    "device.capabilities": spec("Discover this Android device's features, permission readiness and workspace."),
    "device.status": spec("Actual Muse connection state, pending events and recent command outcomes; no credentials."),
    "apps.list": spec("List launchable apps with their human names and package identifiers."),
    "screen.show": spec("Show a card on this device. Buttons produce screen.action events. Requires foreground or overlay grant.",
                        optional={"title": TEXT, "text": TEXT, "image": URL,
                                  "buttons": field("array", "Up to 6 objects: id, label."),
                                  "ttl_s": field("integer", "Hide after 1..86400 seconds; omit to keep open.")}),
    "screen.clear": spec("Close the current content screen."),
    "screen.status": spec("Read what the content screen actually rendered."),
    "media.play": spec("Play audio/video on this Android device without needing a Cast receiver. Returns a job and observed player state.",
                       {"url": URL}, {"title": TEXT, "mime": TEXT,
                                      "queue": field("array", "Additional media URL strings, max 50."),
                                      "subtitle": URL}),
    "media.control": spec("Control our own native player; does not control another app.",
                          {"action": field("string", "pause, resume, stop, next, previous, seek, volume.")},
                          {"value": field("number", "seek: seconds; volume: 0..1.")}),
    "media.status": spec("Read observed native player state, position, queue and playback errors."),
    "speech.say": spec("Speak text using the installed Android TTS engine. Returns a job; speech.status confirms completion.",
                       {"text": TEXT}, {"language": field("string", "BCP-47 language tag, e.g. zh-TW or en-US."),
                                        "rate": field("number", "Speech rate 0.5..2.0.")}),
    "speech.stop": spec("Stop speaking."),
    "speech.status": spec("TTS initialization, supported current voice and observed utterance state."),
    "voice.listen": spec("Open the visible push-to-talk screen. Recording starts only when the user taps Listen."),
    "camera.capture": spec("Open the visible camera screen. The user grants permission and taps Take photo; files stay in workspace."),
    "vision.analyze": spec("Offline bundled OCR and barcode recognition of a workspace image; no image upload.",
                           {"path": field("string", "Relative workspace image path.")},
                           {"mode": field("string", "text, barcode, or both (default).")}, 45000),
    "sensors.read": spec("Read battery, power, network and available ambient/motion sensor samples. Unsupported values stay absent."),
    "cast.discover": spec("Discover Cast receivers on the LAN, with stable IDs and friendly names.", timeout=15000),
    "cast.devices": spec("List remembered Cast devices and room names."),
    "cast.name": spec("Assign a friendly name/room to an already discovered Cast receiver.",
                      {"id": NAME, "name": NAME}, {"room": NAME}),
    "events.list": spec("Read recent local events and delivery state; does not publish them."),
    "events.emit": spec("Create a local event. Notify is opt-in, and expires rather than sending a stale message.",
                        {"type": NAME}, {"data": field("object", "Event fields."),
                                         "notify": field("boolean", "Forward to Muse if locally enabled. Default false."),
                                         "ttl_s": field("integer", "Expiry 1..86400 seconds, default 300.")}),
    "automation.list": spec("List saved local scenes and event/interval rules."),
    "automation.put": spec("Save an offline scene or rule. Only bounded display/media/speech and locally-enabled home actions are allowed.",
                           {"id": NAME, "actions": field("array", "1..10 objects: command and params.")},
                           {"event": NAME, "interval_s": field("integer", "At least 60 seconds. No catch-up execution."),
                            "match": field("object", "Exact event fields to match."),
                            "cooldown_s": field("integer", "Minimum seconds between event runs, default 30."),
                            "enabled": field("boolean", "Default true.")}),
    "automation.run": spec("Run one saved scene locally.", {"id": NAME}, timeout=120000),
    "automation.delete": spec("Remove one saved scene/rule.", {"id": NAME}),
    "home.status": spec("Home Assistant connection/readiness, without credentials."),
    "home.states": spec("Read entities from the Home Assistant configured locally.", optional={"entity_id": NAME}),
    "home.call": spec("Call a Home Assistant action. Local settings must allow actions; explicit entity IDs required.",
                      {"domain": NAME, "service": NAME, "entity_id": field("string", "One entity ID or comma-separated IDs.")},
                      {"data": field("object", "Additional action data.")}),
    "mqtt.status": spec("Read configured MQTT connection/subscription state."),
    "mqtt.publish": spec("Publish beneath the locally configured topic prefix, only when local settings allow publishing.",
                         {"topic": NAME, "payload": TEXT}),
    "media.cache": spec("Download an HTTP(S) resource into the workspace for offline playback; maximum 64 MiB.",
                        {"url": field("string", "HTTP(S) URL without embedded credentials."),
                         "path": field("string", "Relative workspace destination.")}, timeout=120000),
}


_FIELD_TYPES = ("string", "integer", "number", "boolean", "object", "array")


def custom_spec(description, required=None, optional=None, timeout=30000):
    """Definition-time checked `spec` for Asta custom commands (v2).

    Pattern for each custom command: one entry in CUSTOM_SPECS below, added in the
    same change as its Kotlin handler registered in `AstaCommands`. A command in the
    catalog without a handler would be advertised to Muse and then fail, so the
    five v2 commands are added one by one with their handlers, not up front.
    """
    if not isinstance(description, str) or not description.strip() or not description.isascii():
        raise ValueError("custom command needs a short English (ASCII) description")
    required, optional = required or {}, optional or {}
    if required.keys() & optional.keys():
        raise ValueError("parameter cannot be both required and optional")
    for key, f in {**required, **optional}.items():
        if not (isinstance(f, dict) and f.get("type") in _FIELD_TYPES and f.get("description")):
            raise ValueError(f"parameter {key}: needs a known type and a description")
    if not isinstance(timeout, int) or isinstance(timeout, bool) or not 1000 <= timeout <= 120000:
        raise ValueError("timeout_ms must be 1000..120000")
    return spec(description, required, optional, timeout)


def merge_custom(base, custom):
    """Return base + custom; a custom name may never shadow an existing command."""
    clash = sorted(base.keys() & custom.keys())
    if clash:
        raise ValueError("custom command shadows existing: " + ", ".join(clash))
    return {**base, **custom}


# v2 custom commands (tasks 3.1-3.18). Each entry has its Kotlin handler in AstaCommands; types
# are checked here, value ranges (length, bounds, known names) on the Kotlin side.
CUSTOM_SPECS = {
    "glance.set": custom_spec(
        "Set the glance card on the home screen (writes asta/glance.json). Silent.",
        {"text": field("string", "Main text, 1..80 characters.")},
        {"meta": field("string", "Secondary line, up to 60 characters."),
         "icon": field("string", "Icon name from the device icon set, e.g. schedule, alarm, bolt."),
         "urgency": field("string", "U0, U1, U2 or success. Default U0."),
         "progress": field("number", "Progress bar 0..1."),
         "ttl_s": field("integer", "Hide after 1..86400 seconds."),
         "private": field("boolean", "Hidden while guest mode is on. Default false.")}),
    "timer": custom_spec(
        "Local countdown timer with alarm sound and spoken notice when done; works offline.",
        optional={"action": field("string", "set (default), cancel or status."),
                  "seconds": field("integer", "set: duration 1..86400 seconds."),
                  "label": field("string", "set: label up to 40 characters, default Timer."),
                  "id": field("string", "set: optional id, same id replaces; cancel: required.")}),
    "note": custom_spec(
        "Short local notes shown on the Tools screen. Silent; max 20 notes.",
        optional={"action": field("string", "add (default), list, delete or clear."),
                  "text": field("string", "add: note text, 1..280 characters."),
                  "id": field("string", "delete: note id from add or list.")}),
    "quick_actions": custom_spec(
        "Big buttons on the Tools screen; a tap emits the quick_action.tapped event.",
        {"action": field("string", "set, get or clear.")},
        {"items": field("array", "set: 1..4 objects with id (max 24), label (max 16), optional icon.")}),
    "mood": custom_spec(
        "Show a mood pose on the avatar for a while; never overrides listening or speaking.",
        {"mood": field("string", "calm, focus, alert, sleepy, uneasy or clear.")},
        {"ttl_s": field("integer", "Duration 5..3600 seconds, default 120.")}),
}
SPECS = merge_custom(SPECS, CUSTOM_SPECS)

# v2 voice loop (tasks 5.3-5.4, spec voice-loop, D17). Kept apart from the five custom commands
# above. Handler: AstaCommands.WORKER_NAMES (runs on the worker thread; records up to 30 s).
# The result carries a workspace path + metadata only; Muse fetches the audio with file.read.
VOICE_SPECS = {
    "voice.record": custom_spec(
        "Record the microphone to a workspace OGG/Opus file (mono, 16 kHz) while a visible red "
        "recording indicator shows; returns path and metadata, fetch the audio with file.read. "
        "Refused without mic permission, while another recording runs, when the mic is busy, or "
        "in quiet hours without recent owner interaction. Files are deleted after 10 minutes.",
        optional={"max_seconds": field("integer", "Maximum duration 1..30 seconds, default 15.")},
        timeout=50000),
}
SPECS = merge_custom(SPECS, VOICE_SPECS)


def catalog(developer=False):
    from androidtv.tv import TV_COMMAND_SPECS
    result = deepcopy({k: v for k, v in _BASE.items()
                       if k in ("system.run", "file.read", "file.write", "device.health")})
    result.update(deepcopy(TV_COMMAND_SPECS))
    result.update(deepcopy(SPECS))
    result["tv.launch"]["description"] = "Launch an Android app by package or open an HTTP(S) URL. Reports dispatch, not visibility."
    result["tv.cast"]["optional"]["device"] = field("string", "Remembered receiver ID, friendly name, or room; use cast.discover first.")
    for name in ("file.read", "file.write"):
        result[name]["required"]["path"]["description"] = "Path inside the device workspace. Relative paths preferred; no symlinks."
    result["system.run"]["description"] = "TRUSTED DEVELOPER MODE ONLY: Android /system/bin/sh as app UID, with access to app credentials."
    if not developer:
        result.pop("system.run")
    return result


def validate(command, params, specs):
    if not isinstance(params, dict):
        raise ValueError("params must be an object")
    if len(json.dumps(params, allow_nan=False).encode()) > 128 * 1024:
        raise ValueError("request exceeds 128 KiB")
    entry = specs.get(command)
    if entry is None:
        raise ValueError("unsupported command")
    required, optional = entry["required"], entry["optional"]
    if set(required) - params.keys():
        raise ValueError("missing: " + ", ".join(sorted(set(required) - params.keys())))
    if params.keys() - (required.keys() | optional.keys()):
        raise ValueError("unknown parameters")
    types = {"string": str, "integer": int, "number": (int, float), "boolean": bool,
             "object": dict, "array": list}
    for key, value in params.items():
        kind = (required.get(key) or optional[key])["type"]
        if not isinstance(value, types[kind]) or (kind in ("integer", "number") and isinstance(value, bool)):
            raise ValueError(f"{key} must be {kind}")
        if isinstance(value, float) and not math.isfinite(value):
            raise ValueError(f"{key} must be finite")
