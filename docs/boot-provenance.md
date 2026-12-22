# Android boot provenance

Each `BootMeasure` has a `BootProvenance` in `BootCar.provenance`. The six fields are
opening width and height, floor length and width, interior height and the optional
seats-down length. `Prefs.bootProvenance` exposes the same map even without a car.

| Status | Evidence |
| --- | --- |
| `CATALOGUE` | A published figure with its source name and URL |
| `ESTIMATED` | An estimate, with its source when published |
| `TYPED` | An accepted keyboard entry |
| `MEASURED_AR` | An accepted AR tape result |
| `UNKNOWN` | No figure or insufficient evidence of its origin |

The existing `fallback` set still identifies stand-ins used for rendering. A missing
catalogue figure has no citation. The existing `estimated` and `yours` sets keep
their screen and sharing semantics. Provenance stays local and has no effect on
the check, units, rounding or link format.

## Writes

Selecting a car replaces all six records. A correction, even confirmation of the
same number, updates just that field and drops its citation. The car ID, original
reference list and other five records survive. The optional length uses the same
keyboard rule. The AR picker continues to offer the five standard fields.

In the active SharedPreferences file, keep the existing centimetre floats and
flags. Store the status name under `boot_origin_<TapeTarget>` and the optional
citation in string keys with suffixes `_name` and `_url`. Apply value, flags and
provenance together. The private check editor copies these `boot_` keys along
with the other space data and replaces them for an incoming boot.

## Reading 3.7.6 (47208ed)

Read legacy records in place. Keep the saved ID, floats, fallback list, example
and folded-length flags intact. A true `boot_own_<TapeTarget>` means the user
confirmed that field. Keep it in `yours` with origin `UNKNOWN` because 3.7.6 used
the same flag for keyboard and tape. The global `boot_typed` flag cannot identify
either method.

For untouched fields, recover a catalogue citation or estimate only when the
saved car ID resolves and the stored value matches that field exactly. Respect
the saved fallback markers. Never infer a car from matching numbers or credit
a display default as a measurement. On the first correction, save the recovered
records alongside the edit so subsequent opens retain the same evidence.
