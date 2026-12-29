# Apple build evidence for #38

## Base

The base is `15ddbcf2bbd4`. Its Git tree `b7e430827383` is identical to `1aa2da5c3f1f`, the [verified run for #37](https://github.com/Hayzee28/Weather/actions/runs/52181941112). This establishes the following **baseline only**. Record fresh candidate evidence in the PR.

| Check | Baseline |
| --- | --- |
| Catalogue and acceptance | 13 + 11 Python checks. Regeneration found 819 routes and 28 gaps in 847 locations. |
| Shared tests | 86 Android local, 83 JVM, 83 Node.js, 86 iOS simulator |
| Layout harness | 33 layouts apiece on Android, iPhone and iPad |
| Delivery | Standard Android debug APK, digest and BUILD.txt. Android live verification and Apple simulator startup. |

The starting tree contains no Linux or Windows installer. Both use the desktop JVM tests for portability. There were no open platform PRs at branch creation. Check the latest integration base again before merging. Keep Android device acceptance under #7.

Use [the foundation commands](../docs/foundation.md) and [acceptance steps](../docs/acceptance.md) for comparison. Keep live, simulated, physical and repeatable results separate. Only record public sample data and aggregate results.
