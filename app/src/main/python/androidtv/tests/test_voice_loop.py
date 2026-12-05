"""voice.record in the catalog and the file.read latency hook (tasks 5.3, 5.5; spec voice-loop)."""
import pytest

from androidtv.commands import CUSTOM_SPECS, SPECS, VOICE_SPECS, catalog, custom_spec, validate
from androidtv.voice import is_recording_first_read, note_recording_read


def test_voice_record_is_registered_apart_from_the_five_custom_commands():
    assert set(VOICE_SPECS) == {"voice.record"}
    assert "voice.record" not in CUSTOM_SPECS
    assert "voice.record" in SPECS
    assert "voice.record" in catalog()


def test_voice_record_follows_the_custom_spec_pattern():
    entry = VOICE_SPECS["voice.record"]
    assert entry == custom_spec(entry["description"], entry["required"], entry["optional"], entry["timeout_ms"])
    assert entry["required"] == {}
    assert set(entry["optional"]) == {"max_seconds"}
    assert entry["optional"]["max_seconds"]["type"] == "integer"
    # Recording runs up to 30 s, so the command timeout must exceed that with margin.
    assert entry["timeout_ms"] > 30000


@pytest.mark.parametrize("params", [{}, {"max_seconds": 1}, {"max_seconds": 10}, {"max_seconds": 30}])
def test_valid_voice_record_calls(params):
    validate("voice.record", params, SPECS)


@pytest.mark.parametrize("params,message", [
    ({"max_seconds": "10"}, "max_seconds must be integer"),
    ({"max_seconds": True}, "max_seconds must be integer"),
    ({"max_seconds": 10.5}, "max_seconds must be integer"),
    ({"seconds": 10}, "unknown parameters"),
])
def test_invalid_voice_record_types_are_rejected(params, message):
    # Ranges (0, 31) are checked by the Kotlin side (VoiceRecordPolicy), like the other v2 commands.
    with pytest.raises(ValueError, match=message):
        validate("voice.record", params, SPECS)


def test_description_never_promises_audio_in_events():
    text = VOICE_SPECS["voice.record"]["description"]
    assert "file.read" in text
    assert "base64" not in text.lower()


@pytest.mark.parametrize("params,expected", [
    ({"path": "voice/rec-1733400000000-0.ogg"}, True),
    ({"path": "voice/rec-1733400000000-12.ogg", "offset": 0}, True),
    ({"path": "/voice/rec-1-1.ogg"}, True),
    ({"path": "voice/rec-1733400000000-0.ogg", "offset": 65536}, False),  # later chunk
    ({"path": "voice/.rec-1-0.ogg.part"}, False),
    ({"path": "voice/other.ogg"}, False),
    ({"path": "asta/glance.json"}, False),
    ({"path": "voice/rec-1-0.ogg", "offset": True}, False),
    ({}, False),
    ("voice/rec-1-0.ogg", False),
])
def test_first_read_detection(params, expected):
    assert is_recording_first_read(params) is expected


def test_hook_forwards_only_recordings_and_never_raises():
    calls = []

    class Fake:
        def noteFileRead(self, path):
            calls.append(path)

    assert note_recording_read({"path": "voice/rec-5-0.ogg"}, hook=lambda: Fake()) is True
    assert note_recording_read({"path": "notes.json"}, hook=lambda: Fake()) is False
    assert calls == ["voice/rec-5-0.ogg"]

    def broken():
        raise RuntimeError("no java")

    assert note_recording_read({"path": "voice/rec-5-0.ogg"}, hook=broken) is False
    # Without Chaquopy (host tests) the default hook fails quietly as well.
    assert note_recording_read({"path": "voice/rec-5-0.ogg"}) is False
