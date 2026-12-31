# Narrowing a local search

## Baseline for #47

The following results came from replaying the public catalogue on the JVM at
`15ddbcf`. The row limits and focus behaviour below follow the original Compose
code. They are separate from an emulator observation.

| Input | Original result |
| --- | --- |
| `saint` | 32 matches. The first 12 end at Saint-Léonard, NB. The next is Saint-Jean-sur-Richelieu, QC. |
| `s000`, `s00006`, `s000063` | No matching area |
| `s0000635` | Montréal, QC |
| Empty, spaces, or `...?!` | Empty picker and local-search hint |
| `Atlantis` | No matching area |

1. Focus the field and enter `saint`. The title, input and results all scroll together.
2. Scroll past Saint-Léonard and activate **Show more areas**. The list grows from 12 to 24 rows, then to 32 on a second activation. There is no count. Show more only changes the limit. It does not explicitly move focus or dismiss the keyboard.
3. To narrow the list, scroll back to the field and tap it, or navigate back to it with the keyboard. Edit the text manually. Editing resets the limit without resetting the screen scroll position. Only tapping a selectable area explicitly clears focus.
