"""Voice-loop helpers on the Python side (spec voice-loop, task 5.5).

Only one job: tell the Kotlin voice loop that Muse started reading a recording with
`file.read` (latency marker T3). Measurement must never change behaviour, so every failure
is swallowed and the read itself is untouched.
"""
import re

_RECORDING = re.compile(r"^/?voice/rec-[0-9]{1,16}-[0-9]{1,4}\.ogg$")


def is_recording_first_read(params):
    """True for the first chunk (offset 0) of a recording path written by voice.record."""
    if not isinstance(params, dict):
        return False
    path = params.get("path")
    offset = params.get("offset", 0)
    if not isinstance(path, str) or isinstance(offset, bool) or offset not in (0, 0.0):
        return False
    return bool(_RECORDING.match(path))


def _kotlin_hook():  # pragma: no cover - needs the Chaquopy runtime on Android
    from java import jclass
    return jclass("ai.muse.gadgeteverywhere.asta.voice.VoiceTurns")


def note_recording_read(params, hook=None):
    """Forward marker T3 to Kotlin; returns True when forwarded. Never raises."""
    try:
        if not is_recording_first_read(params):
            return False
        (hook or _kotlin_hook)().noteFileRead(params["path"])
        return True
    except Exception:
        return False
