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

## Checking the picker

Use a disposable emulator for the automated run. The standard offline replay invokes
`androidApp/picker-search-check.py` on the traffic-check build. It restores text
size and keyboard preferences when it finishes.

1. At 150% text, tap the field and enter **saint**. Expect **12 of 32 areas**.
   Press Search or Enter. The keyboard should close without choosing a place.
2. Scroll to **Show more areas**. The first additional row should appear where
   that button was. Continue to **Saint-Basile-le-Grand, QC**. The field stays
   within reach. With a hardware keyboard, use Tab to navigate and Ctrl+F
   or Command+F to return to the field.
3. Use **Clear search**. The field should keep focus and the hint should return.
   Type **s000** and then **0635**. The first page narrows to Montréal, QC.
   Press Enter again and confirm the picker stays open.
4. In French, repeat with **Afficher plus de secteurs** and **Effacer la recherche**.
   Search for **Eureka** and check that the unavailable result cannot be selected.
   The search controls should leave any saved area and all weather requests alone.
