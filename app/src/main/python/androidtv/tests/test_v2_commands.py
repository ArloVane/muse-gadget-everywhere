"""v2 custom commands in the catalog (tasks 3.1, 3.8, 3.10, 3.12, 3.18; spec custom-commands)."""
import pytest

from androidtv.commands import CUSTOM_SPECS, SPECS, catalog, custom_spec, validate

V2 = ("glance.set", "timer", "note", "quick_actions", "mood")


def test_exactly_the_five_v2_commands_are_registered():
    assert set(CUSTOM_SPECS) == set(V2)
    for name in V2:
        assert name in SPECS
        assert name in catalog()


def test_entries_follow_custom_spec_pattern():
    for name, entry in CUSTOM_SPECS.items():
        assert entry == custom_spec(entry["description"], entry["required"], entry["optional"], entry["timeout_ms"]), name
        assert entry["description"].isascii(), name


@pytest.mark.parametrize("command,params", [
    ("glance.set", {"text": "Shift baito 18:00", "urgency": "U1", "ttl_s": 3600}),
    ("glance.set", {"text": "Tagihan sewa", "private": True, "progress": 0.5, "meta": "m", "icon": "bolt"}),
    ("timer", {"seconds": 120, "label": "ayam goreng"}),
    ("timer", {"action": "cancel", "id": "x"}),
    ("timer", {"action": "status"}),
    ("note", {"text": "beli sabun cuci"}),
    ("note", {"action": "list"}),
    ("note", {"action": "delete", "id": "n1"}),
    ("quick_actions", {"action": "set", "items": [{"id": "gym", "label": "Mulai gym", "icon": "fitness_center"}]}),
    ("quick_actions", {"action": "clear"}),
    ("mood", {"mood": "focus", "ttl_s": 60}),
    ("mood", {"mood": "clear"}),
])
def test_valid_calls_pass_catalog_validation(command, params):
    validate(command, params, SPECS)


@pytest.mark.parametrize("command,params,message", [
    ("mood", {"mood": "calm", "volume": 3}, "unknown parameters"),
    ("mood", {}, "missing: mood"),
    ("glance.set", {}, "missing: text"),
    ("glance.set", {"text": "x", "private": "yes"}, "private must be boolean"),
    ("glance.set", {"text": "x", "ttl_s": 1.5}, "ttl_s must be integer"),
    ("timer", {"seconds": "120"}, "seconds must be integer"),
    ("timer", {"seconds": True}, "seconds must be integer"),
    ("note", {"text": 5}, "text must be string"),
    ("quick_actions", {"items": []}, "missing: action"),
    ("quick_actions", {"action": "set", "items": {}}, "items must be array"),
])
def test_wrong_names_and_types_rejected_before_native(command, params, message):
    with pytest.raises(ValueError, match=message):
        validate(command, params, SPECS)
