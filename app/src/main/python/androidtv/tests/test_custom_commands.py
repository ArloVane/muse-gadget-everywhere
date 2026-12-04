"""Catalog/validation pattern for Asta custom commands (tasks 2.5)."""
import pytest

from androidtv import commands
from androidtv.commands import (CUSTOM_SPECS, SPECS, catalog, custom_spec, field,
                                merge_custom, validate)


def sample():
    return custom_spec(
        "Example custom command.",
        {"seconds": field("integer", "Duration.")},
        {"label": field("string", "Label."), "ratio": field("number", "0..1."),
         "flag": field("boolean", "Flag."), "extra": field("object", "Extra.")})


def specs_with_sample():
    return merge_custom(SPECS, {"sample.cmd": sample()})


def test_custom_spec_shape_matches_builtin_pattern():
    s = sample()
    assert set(s) == {"description", "required", "optional", "timeout_ms"}
    assert s["timeout_ms"] == 30000
    assert set(s) == set(next(iter(SPECS.values())))


def test_valid_params_pass():
    validate("sample.cmd", {"seconds": 5, "label": "x", "ratio": 0.5}, specs_with_sample())


@pytest.mark.parametrize("params,message", [
    ({}, "missing: seconds"),
    ({"seconds": 5, "volume": 3}, "unknown parameters"),
    ({"seconds": "5"}, "seconds must be integer"),
    ({"seconds": True}, "seconds must be integer"),
    ({"seconds": 5, "ratio": True}, "ratio must be number"),
    ({"seconds": 5, "ratio": float("nan")}, "JSON compliant|finite"),
    ({"seconds": 5, "label": 7}, "label must be string"),
    ({"seconds": 5, "flag": "yes"}, "flag must be boolean"),
    ({"seconds": 5, "extra": []}, "extra must be object"),
    ({"seconds": 5, "label": "x" * 140000}, "128 KiB"),
])
def test_invalid_params_rejected(params, message):
    with pytest.raises(ValueError, match=message):
        validate("sample.cmd", params, specs_with_sample())


def test_params_must_be_object_and_command_known():
    with pytest.raises(ValueError, match="params must be an object"):
        validate("sample.cmd", [], specs_with_sample())
    with pytest.raises(ValueError, match="unsupported command"):
        validate("sample.cmd", {"seconds": 1}, SPECS)


@pytest.mark.parametrize("kwargs", [
    {"description": ""}, {"description": "   "}, {"description": "Bahasa campur é"},
    {"description": "ok", "required": {"a": {"type": "string"}}},
    {"description": "ok", "required": {"a": field("float", "bad type")}},
    {"description": "ok", "required": {"a": field("string", "x")}, "optional": {"a": field("string", "x")}},
    {"description": "ok", "timeout": 0},
    {"description": "ok", "timeout": 999999},
])
def test_custom_spec_rejects_malformed_definitions(kwargs):
    with pytest.raises(ValueError):
        custom_spec(**kwargs)


def test_merge_refuses_to_shadow_existing_commands():
    with pytest.raises(ValueError, match="shadows existing: speech.say"):
        merge_custom(SPECS, {"speech.say": sample()})
    with pytest.raises(ValueError, match="file.read"):
        merge_custom(catalog(), {"file.read": sample()})


def test_custom_specs_registered_in_catalog_and_valid():
    # Whatever is in CUSTOM_SPECS (empty until tasks 3.x) must reach the catalog intact.
    assert CUSTOM_SPECS.keys() <= SPECS.keys()
    cat = catalog()
    for name, entry in CUSTOM_SPECS.items():
        assert cat[name] == entry
        custom_spec(entry["description"], entry["required"], entry["optional"], entry["timeout_ms"])


def test_every_catalog_entry_is_well_formed():
    for name, entry in catalog().items():
        assert entry["description"], name
        assert isinstance(entry["required"], dict) and isinstance(entry["optional"], dict), name
        assert not entry["required"].keys() & entry["optional"].keys(), name
        for f in {**entry["required"], **entry["optional"]}.values():
            assert f["type"] in commands._FIELD_TYPES and f["description"], name


def test_developer_only_command_stays_hidden():
    assert "system.run" not in catalog()
    assert "system.run" in catalog(developer=True)
