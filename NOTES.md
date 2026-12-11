# SchoolManager, Kotlin Compose and Room

## Purpose

Android app for school vocabulary: subjects, chapters, words, translations and tests.
The repository is the source.
This note holds only what is not in `DEVELOPMENT.md`.

## Note file

`NOTES.md` is a hardlink to this note. A git checkout can break the link.
Component behavior and design live here.
Layer boundaries, workflows, build instructions and open items live in `DEVELOPMENT.md`.

## Session environment

### Tools

- `adb` is at `/usr/bin/adb`.
- The emulator is `emulator-5554`.
- Only debug builds go to the emulator.

### Build

- Use `/usr/lib/jvm/java-21-openjdk` for gradle.
- The JBR is `/opt/android-studio/jbr`, Java 25.
- `JAVA_TOOL_OPTIONS` prints a local warning line.
- `GRADLE_USER_HOME` is `~/.cache/gradle`, wrapper 9.9.2.
- The SDK path is in `local.properties`.
- Build-tools 36.0.0 holds `apksigner`.
- `--offline` works after an IDE sync.

## Components

### Data model

- One `item` table holds chapters, words, translations, notes and the root.
- One `item_link` M:N table holds containment, 0-based positions and reference flags.
- The invisible root's children are the subjects.
- Counters live on words.
- A container rate sums words below plain links only, so referenced content never counts.
- The schema uses destructive fallback, with no migrations before a release.
- The reference project models the database only, never the UI.

### Explorer

- `ExplorerViewModel` holds the shared core: history, search, selection, list and info strip.
- The root page is Subjects, plural, and its info line counts the same word.
- A created row is a Subject too, singular, in the palette and the editor.
- Chapter and subject creation keep the current container open.
- `ItemRow` is the displayed row, it owns its display state and publishes its own changes.
- Room's table-change flow refreshes existing rows and container info in place.
- A mark, a flip or an edit therefore publishes no list, only a row list change does.
- `RowView` is what a row renders, `ItemRow` for the live list and `StaticRow` for a sample.
- The list reports a row by its index, like the drag and select gestures already do.
- Back cancels the selection, goes up one level, cancels the armed move, then asks for a second exit press.
- The open drawer hides background semantics and focuses its semantic panel.
- The drawer press runs the same ladder in one go, an armed paste rides along.
- The picker leaves on one back press.
- A container load re-anchors at the top, except an import target or a Go-to hit.
- Rows preload flip content at open, and the cost is accepted.
- An unpreloaded row reads on io once.
- A sideways FAB move does not climb.
- A downward move shows the FAB and resets travel.
- A browse load publishes the rows, breadcrumbs and fresh container info together.
- Only a load landing shows the FAB again.
- Insert and delete keep the FAB hidden.
- The base fan stays fixed, with the two secondary actions at two-thirds diameter plus 7dp; import lifts clear of the bottom and both shift left by one caption height.
- Both secondary actions take two thirds of a primary button, the size that balances the neighbour gap against their smaller size.
- A hidden New button ends its standing palette.
- The New palette keeps the back key while it shows, so no navigation runs under it.
- An append reveals its row only when the screen does not show it whole.
- A viewport resize lets only stable bounds start or continue a reveal.
- A delayed create updates the screen only while its originating location stays open.
- The reveal obeys the phone's animation setting, an off setting places the list at once.
- Rows appear and leave without a fade, so a fast scroll shows no shimmer.
- A long-press starts selection, with the row number toggling each row.
- A long-press drag on an unselected row selects the range, and a selected row moves where the list has an order.
- A reorder drag moves every selected row in shown order, while a counted proxy alone follows the finger.
- A drop boundary at the edge of a moving row is a place the run already fills, so it changes nothing.
- The drop marker shows only where the release would move the run.
- A dragged run is selected, so its slots stay tinted until the drop.
- A selection press shows the action strip at once, while a reorder press holds it away until the lift.
- The row number toggles the row's selection or pick in every list that selects.
- In the default view, a number press selects its row and arms an immediate reorder.
- In selection mode, a number tap toggles on release, while an immediate drag paints the anchor's opposite state.
- The row number's tap area grows by the reaction margin over the type icon.
- The spot spans the band's full height.
- The type icon keeps only the row's default tap and long press at a zero margin.
- The settings slider sets the margin in percent, and an example row shows the spot.
- A cancelled gesture only cleans up, so it never reorders or creates a row.
- The row tap keeps its own meaning.
- A picker row tap opens or flips an unpicked row, and takes a pick back otherwise.
- A chosen action ends the selection, whether it runs or refuses.
- The strip fits as many configured actions as width allows, and More holds the rest.
- Add to test joins old action orders at the end, so the existing strip actions keep their places.
- A top-bar action without an icon always goes to the More menu, which shows its text.
- The view model names the menu kind, the search door and the file doors of its own list.
- One menu door serves every host, so no screen picks a menu kind by hand.
- One menu door answers select all, sort, filter and clear filter for every host.
- One row tap flips a word or opens a folder for every host, and the host keeps notes and inert hits.
- The shared picker takes its purpose title from the caller: test sources or a reference.
- One menu host holds a button and its dropdown in one box, so a menu opens at its own button.
- A host that opens no file lists no import row.
- Settings highlights use the same capacity calculation as the shown strips.
- The picker shows the same container info line as the explorer, so no hint line replaces it.
- A strip label stays centered and ellipsizes when its slot cannot hold the full text.
- A label with no glyph keeps the glyph slot, so one strip never splits its labels.
- The top More button hides while a selection runs.
- Move applies only to a browse list.
- The settings editor orders both action families and names their destination strips at the current width.
- Action rows arm reorder from an icon or a row long press, with edge auto-scroll for offscreen targets.
- The row-hold threshold fires one haptic and immediately shows the dragged row and its insertion separator, with auto-scroll starting only after movement.
- The dragged row uses 55% opacity while hovering, so neighboring rows remain visible.
- A scroll claimed before the threshold cannot arm the drag or fire its feedback.
- The static top actions follow `top_actions`, whose icons and More rows sit after pinned Search.
- Top actions estimate capacity at 1.2 per slot, while titles and search keep 96 dp of intrinsic minimum space.
- One pinned top-bar slot switches from Search to Filter while the field is open.
- The top arrow cancels the selection and an armed move.
- An armed move occupies the top line, with cancel and paste in its strip.
- An armed paste and the picker gather one `GatheredRows` list across folders instead of selecting.
- Gathered rows show their mark in every list that shows them.
- A tap on a gathered row takes the mark back instead of opening or flipping it.
- A long-press toggles a row in the gather, and a drag carries the mark the press left on it.
- A press that takes a row out therefore clears every row its drag crosses.
- The gather mark is its own row state, so navigation keeps it while it clears a selection.
- The test-source picker lets a held chapter and its whole view stand for each other.
- Expansion takes in only children the gather does not hold yet.
- Collapse replaces only picks made under the leaving parent, so reference picks survive.
- Picker Select closes the current view with the same collapse as back.
- A reload of the open container never leaves its view.
- The swap reads the direct parent only, so a held ancestor and a search list never take part.
- An emptied gather ends the paste like its cancel, an empty picker hides its strip.
- The drag that emptied the gather keeps owning its steps, so no selection starts under it.
- Select all mutes while a paste waits, search, sort and navigation stay.
- A status edits only the first info line, so the container description below it stays.
- The paste mutes for a folder that would refuse the gather or already holds all of it.
- A cut home row pasted onto its reference turns that link plain and keeps its slot.
- A gather with one row left to move keeps the paste live, and its tap names the reason.
- A paste read is cancelled on navigation, so only the open folder answers.
- An unavailable action keeps its place and mutes, with the reason in a notice.
- Only a mode takeover may replace a control.
- A reference jump opens its source without a pulse.
- A breadcrumb click keeps only the clicked ancestor chain, so back walks its levels and never returns to an unrelated branch.
- A view keeps its scroll, sort order and flip sides.
- Going back restores the parent view state.
- A sibling swipe restores that sibling's view state.
- Going up forgets the level left behind, so its child reopens at the top.
- An explicit `Original order` clears only the sort memory.
- Every host offers `Original order` on the browse lists it sorts itself.
- The sort menu puts original order first, then each pair ascending before descending, with ▲ and ▼ naming direction.
- Random gives the shown rows a fresh order on every pick.
- A small up button stays fixed at the right of the breadcrumbs, including before the first crumb.
- The breadcrumb presets use fixed heights, with horizontal padding added only in spacious mode.
- Sibling swipes follow the parent view's sort order, not raw database order.
- The shared explorer frame carries the swipe, so the picker and the import mover switch siblings too.
- Every explorer offers search and filter, so the mover searches its tree too.
- Only the default explorer reorders, and only it and the picker mark rows.
- The view-state store lives with the view model, so rotation keeps it and restart drops it.
- A search round trip restores the same view state.
- The scaffold restores the scroll anchor and reports the live scroll for every host.

### Search

- The index preloads the open container subgraph, so matching runs in memory with no id-list queries.
- Search stays available in every explorer state except the subjects root.
- A search started from a selection reads the selected rows and their content only.
- The scope holds until the search ends, so a refined query never widens it.
- The picker marks its sources, so its search stays unlimited.
- A query matches names and translations, and a typed translation finds its words.
- A translation answers only the text parts, the type and the counters are read from its word.
- Only a word answers a number, so no chapter or note matches a rate or a count.
- Queries and candidate text are trimmed, except the exact-case contains filter, which keeps both.
- A new query cancels the pending run, with results published in batches.
- Every non-empty query runs after typing pauses, whatever its length.
- The filter editor builds one criterion at a time: a tag, a comparison and a value.
- The typed text and every criterion of a run must hold.
- The tags are type, name, description, success rate and times tested, each with its own comparisons.
- The dialog captions what a measure counts, and the rate says whether untested rows join.
- An untested rate answers as zero, and the choice keeps those rows out of the run.
- A tag owns one criterion, so applying it again replaces it.
- The field text is literal, the written query syntax is gone.
- The editor holds Apply back, so no run starts from a value that cannot compare.
- A rate stays within 0 and 100 and a count never goes negative.
- An unfinished run reads as searching, an empty finished run names the next step.
- A filter shows as a chip under the header, its body opens the editor, its mark drops it.
- The filter icon and its More entry open the editor directly.
- An open search field pins the filter icon in the search slot.
- The list icons fill the available slots and More holds only the rest.
- The editor offers every tag and loads the applied criterion for the chosen tag.
- A filter applied from a plain list shows its results without opening the field, while an open field keeps its mode and regains focus.
- The info strip names the result count and the rows a limited run read.
- The search menu drops every filter and leaves the typed text running.
- The field stays while it holds text, with or without the keyboard.
- Explorer header and selection menus leave the keyboard with the open search field.
- The filter editor can take the keyboard without closing the search field.
- A keyboard drop on an empty field closes it.
- A pull at the top opens the field, and a reverse before the lift closes it again.
- The rest of that gesture cannot open it again.
- The nav arrow and system back cancel the search, clear the query and restore the cached browse rows.
- Cancellation only deactivates filters, which the next query or Apply reuses in another directory.
- A word hit starts on its translations through the search translate setting.
- Go-to is search-only, opens the hit's parent and pulses the landed row once.
- Live results keep their state across settings changes, which take effect on a new run.
- Edits never rematch an active query, and the join rule of Editing updates its hits too.
- History restores each suspended search's rows, query, filters, scope and scroll, while a new query starts at the top.
- A Go-to read is valid only while its originating search session is still active.
- A drawer root reset drops the query and every suspended search.
- Search rows update through the shared list path, with history state captured only on leaving.
- A search hit shows only the container trail below the search start.
- The diacritics toggle folds plain names and queries, while regex patterns stay as written.

### Editing

- Names and descriptions are trimmed at the write boundary.
- Every change saves immediately, with no save button.
- Keep `passed_tests` and `failed_tests`.
- An edit updates its row in place and reloads no list.
- A rename join onto a word the list does not show keeps the survivor at the edited row.
- A join onto a shown word keeps that word's own row, since the survivor keeps its slot.
- The merged row leaves like any deletion, so the rows behind it renumber.
- Rows sharing a touched translation re-render.

### Flip

- The Flip action swaps the stored word and its translations.
- A flip moves no counters, every row keeps its own through the role change.
- A flipped chapter often reads lower, since a translation holds less history than its word.
- A word tap flips one row.
- A second complete tap within the window flips the shown list to that state, while a swipe or long press forms no pair.
- The first tap picks the word under the finger and is always a word.
- A double tap on empty space below the rows flips all.
- Nothing is remembered between taps.
- A running selection keeps its taps.
- `ItemRow.doubleTapMs` defaults to 300 and persists as `doubleTapMs`.
- Zero disables the group flip.
- A settings change rebuilds the double detector.
- The old settings toggle for flipping all is gone.

### Import

- Import runs in one Room transaction: save and merge by name and type, resolve references, refresh counters.
- Every import door opens the picker, which accepts text files in the word format.
- A word list with anything but chapters at its top level lands in one chapter named after the file.
- At the root that chapter is a subject.
- A target already of that name takes the content itself, and a reference to that row counts as the same target.
- A file whose one top-level container bears the target name merges into the target, in both formats.
- The New palette centre carries the download icon, since it is the only import door.
- Shared files open the import mover as an armed paste, with the shared paste header and action strip.
- The explorer picks the target.
- One top-level container opens directly, and a successful import returns its destination to the main explorer.
- The main explorer shows the imported content and report without an intermediate Done screen.
- Each import carries its own report by id, so a concurrent import cannot replace it and large repair text never enters Binder.
- The popup title stays generic, the file name belongs to the location line.
- That line labels both values: `File <name>, line <number>`.
- Offered fixes come from a single-edit search the parser validates against the whole file.
- The blanked failing line gives the baseline, so a fix never hides an error it caused.
- Text only the user knows stays a localized placeholder.
- Each fix is an instruction: the edit, then the line it produces.
- A lone diagnosis names the same edit, so neither reads as a question.
- A fix removes nothing but a closer alone on its line, never a line, name or word.
- A fix is the whole message, the diagnosis line appears only when no fix survived.
- One repair kind per edit type, so wording and validated edit can never drift apart.
- A suggestion of one character mends the import buffer itself, spaces and tabs aside.
- The buffer re-parses after every such repair, the auto-repair leaves the picked file alone.
- A repair needing user text, a second character or another line is left to the popup.
- The success report counts the repaired lines and lists each one before and after.
- Bare text is incomplete unless a following indented chapter block gives evidence.
- A separator-led line without a description is a word line whose word got lost.
- A note without a description has no word-list line, so the import refuses its export too.
- No outside editor on the phone takes a foreign content URI for text, so the app edits the file itself.
- The failure of a held file opens an editor on its failing character, the report above the file.
- The editor takes the focus on open, so its caret shows and the keyboard comes.
- The reported line is marked and brought into view, its failing column reached from the left.
- The file keeps one line per source line, a long line scrolls aside instead of wrapping.
- The caret of the editor is the text colour of the theme, the mark of the line reads on both palettes.
- The editor keeps its save at the right edge of the row, where every popup of the app waits for the action.
- Save writes the same document through the write grant of the pick and imports it again.
- Repair writes run on IO and retry only after the document write succeeds, while every JSON import exit releases its grant.
- JSON references carry the target kind, and a legacy ambiguous path fails rather than linking the wrong row.
- Container names and descriptions are trimmed before merging and reference lookup.
- HJSON detection skips leading comments and whitespace before choosing the parser.
- A document refusing the write keeps the editor, its note and the typed text.
- A tap aside closes an untouched file only, a typed fix is never thrown away.
- Unclosed chapters, stray description closings and unfinished escapes fail instead of importing silently.
- Source choices expose their full paths through horizontal scrolling.
- The source block of a failure no editor can open uses a monospace block on a contrasting surface.
- A `↓` aligns through measured glyph bounds with the exact symbol or missing-character insertion point.
- Long source lines keep their alignment through horizontal scrolling.
- An unfinished multiline description points to its opening line.
- JSON failures retain the original snackbar path.
- The word-list format separates a word and its translation with `=` or `;`, the arrow divides nothing.
- A finished import reloads the target and scrolls to its last row.

### Notifications

- The first start on Android 13 and later explains the progress notifications before Android asks.
- The explanation names long imports, exports and deletions and says the app works without the permission.
- A refusal is accepted, so no screen asks again.
- The prompt appears from both the main start and a shared-file import.

### Export

- Export requires a selection, so an empty writable set opens no picker.
- The menu shows Export only while selecting.
- Every selected row except a translation exports.
- One exported row uses its own name.
- Several rows in a container use the partial suffix, at the root they use `subjects`.
- The JSON tree writes bare word and note roots at the top, and the importer accepts them.
- Export walks pre-order, writes references as paths and keeps path targets outside the export in place.
- The Export row opens one sheet: a testing-history switch, then Share or Save to file.
- The switch writes the word file when it omits history, the JSON file when it keeps it.
- Its caption names the file that lands and what it leaves out.
- The sheet opens on the format of the last export.
- Share writes a unique cache copy for each export, which the manifest file provider hands to the system sheet at once.
- An earlier share URI keeps its own bytes while a later export publishes.
- The saved file's snackbar still offers Share.

### Test

- A source is a container chain, so a picked chapter covers its words and chains dedup.
- Source entries and word coverage are cached per source, so timing includes translations and undo after Clear needs no reads.
- Source doors serialize across the explorer, picker and setup, and a run converts an immutable source snapshot.
- The sources header carries a clear action, which drops the whole list.
- The picker starts at the explorer position without moving it.
- Clever mode ranks by urgency, otherwise the pick is random.
- The setup screen carries that switch, and its last pick returns with the next setup.
- The setup rows name their units, and captions derive the pool and total time.
- Test replaces the sources with its selection, while Add to test appends its selection.
- Amount, time and clever ordering fold under Advanced, testers were distracted by them.
- The tested side row flips on tap, starting from the setting in a fresh setup, with the word side as default.
- Start waits for a source and says why.
- Unavailable Start fades the whole button once.
- A shared prompt groups by the shown prompt: translation rows normally, the word name when reversed.
- Partial overlap stays separate, and a shared block uses one batched prompt lookup.
- Shared-block answers land on the member that accepts them, whatever the field order.
- A repeated answer fails once in an ordinary shared block.
- Required variant lists may repeat one variant across different words.
- A synonym passes only when every shown translation names its answer.
- The answer hint names the asked side.
- The countdown pauses while the app is away.
- One process-wide run covers preparation, answering and grading, while one activity host brings it back to the front.
- Grading waits for a living host, so rotation neither starts another run nor grades twice.
- Back confirms before ending an ungraded run, and a run-out time reports itself.
- The red button aborts and drops the answers, only Done grades them.
- Requiring all variants accepts any valid answers that cover every side once, with the widest independent part setting the field count.
- An added required answer multiplies that word's time by 1.5.
- A word's time is 5 seconds plus its answer characters times the seconds per character.
- A tested word scores once regardless of variants, while different words score separately.
- Grading matches name variants and linked translations, then counters go up the plain-parent chain.
- Global grading removes each configured answer literal from both sides.
- Ignorable literals use one settings field per value with a trailing empty field.
- A prompt describes the shown side, never the hidden answer.
- Each shown name carries its own description, as many lines as the description setting allows.
- Results round the rate, mark answer edits against the nearest expanded variant and offer a retake.
- The marked answer precedes the complete expected answer, with green matches, gray missing letters and red extra letters.
- A wrong run shows all its typed letters first, then all the missing ones.
- The expected-answer label uses the normal answer color, while its value stays faded.
- The title help icon explains the band and the marks with the report's own rows.
- Every caption of that help is followed by the example it describes.
- A correct variant answer still labels the full variant word.
- Result positions follow item order, with lifetime passed/total only at the trailing edge.
- A result row is a normal word row, so it carries the word icon and the band behind it.
- The report row form is shared, so a help sample renders exactly like a result.

### Settings

- Settings are an exported activity.
- The drawer opens Settings, whose screen has a back arrow.
- A field row focuses its field from the label.
- Ignored answer fields move focus to the next field on Enter.
- The settings list ends with a margin, so its last row clears the screen edge.
- Preference revisions refresh action orders in retained explorer compositions, including after Settings returns.
- Action editors offer move-earlier and move-later semantics beside pointer reordering.

### Dialogs and creators

- A `DialogSpec` stack uses one window per dialog, so dialogs survive rotation.
- A message dialog of a known file offers Edit in place of Copy and stays open through it.
- `CreatorEditorState` owns field state and editing rules, while `CreatorPopup` owns rendering and focus lifecycle.
- Every dialog title takes one header band, as tall as its button row.
- The band is a floor, so a long title takes its second line instead of losing text.
- A header icon holds one square tap slot at the row end, so its tap is not the glyph size.
- The conflict title info icon opens a stacked `InfoPopup`.
- A paused dialog holds the last keyboard inset, and the creator reopens the keyboard on resume.
- The keyboard leaves with the last dialog, so none stays over a screen with no field.
- New creators focus the name field and show the keyboard, edits focus too.
- The add button scrolls to the bottom and focuses the new row.
- A text field reseeds its parent value in a deferred effect, so recomposition cannot clobber it.
- Creator Enter moves from each name to its description, then empty descriptions advance to the next name or confirm the last field.
- Description keyboard options stay fixed while typing, so a non-empty Enter can insert a newline without restarting the input session.
- OK discards blank translation rows, then outlines missing required names red and restores one translation row when none has actual text.
- A note requires its description, since that field is its body.
- Required creator hints append a red asterisk while their default text is visible.
- A new word swaps with its translations through the button beside its name, exchanging escaped-backslash lists both ways.
- The creator name hint names the created or edited type.
- A passive message snackbar leaves on a tap or after 2 s.
- An action snackbar answers only through its action, with no timeout.
- A dialog confirms with the shared `OK`, its button never repeats the action name.

### Theme

- Icons use the Material 24dp standard through `IconSize`.
- The Go-to glyph sits on the center of its 24dp viewport.
- Custom visuals derive from their surroundings.
- Disabled icons only tint, with no separate disabled variants.
- The New palette opens through a semantic click and mirrors primary and secondary choices in RTL from a fixed top-left origin.
- The New palette wears that grey wash solid, so the list never mixes into it.
- The success band's peak alpha comes from the settings slider, 50 % by default.
- Its red-to-yellow side adds a tenth of that peak per failure once a row has three tests, capped at full alpha.
- A chapter or subject adds 1 % of that peak per failure, since its count spans many words.
- The yellow-to-green side fades to half the peak alpha.
- An untested row and an empty container stay untinted, and their separator runs the full line.

### Help

- About covers only what no built-in help of a screen or dialog explains.
- The top bar search filters the tree live while typing, with matches keeping their ancestors and the About block hidden.
- The filter reads the example block of a section too, not only its prose.
- Matches stand open during a search, and closing the field clears the query.
- Header levels differ by band and size, with the deepest carrying depth by indentation.
- Every section header carries a chevron, turned to its open or closed state.
- A one-line topic folds into body text.
- Interaction paths use chevrons and start at the first tap target.
- Each screen explains itself briefly, while the help page keeps only the extras.
- A hidden mechanic gets an inline control or caption before it earns help text.
- The filter dialog and its chips own the filter, so help keeps only the rules they cannot show.
- The success band explains itself in no control, so help names its landmarks and the results help shows the turn.
- Literal examples use monospace code blocks apart from the explanation text.

## Test ownership

- One production decision gets one owner test, no matter how many doors reach it.
- A door list of the same branch becomes one table, the repo idiom of a case map and a loop.
- The lower layer keeps a rule shared with a UI test, the e2e copy goes.
- A UI case is one composition, so a UI run cannot be table-driven across compositions.
- A VisibleForTesting door of production grows its own test beside the real one, so production is driven instead.
- A pure rule needs no database fixture, a Room-backed unit test means the fixture is wrong.

### Coverage gaps the audit found, waiting for their own pass

- Word list: `MISSING_CHAPTER_NAME`, `CHAPTER_OPEN` and `EXTRA_CHAR` as kinds, `DESCRIBED_TEXT`, 9 of 16 fix sentences, both unencodable writer shapes, a lone CR inside a description, `MAX_CANDIDATES` and `MAX_REPAIRS`.
- Import: a nameless translation in a JSON file, the two `resolveTargetRow` fallbacks, the too-deep and load-fail guards, the export failure route.
- Explorer: `pickReferences` and `finishReferencePicker`, `commitForkReferences`, four of the eight sort comparators, `onOtherRowClick` note copy, `armedReferences`, `goToRoot` during a search, the supersede guards of `openSibling`.
- Row: `flipOnto` without a preload, a translation row flipped to its words, `applyPlacement` and `readPlacement`, `applyFresh` of a deleted item, the `searchShowPath` setting.
- Creator: the swap for the three other kinds, `itemNameMissing` of a blank variant part, the note arm of `focusFirstMissing`, the resume without focus, the dirty side of the outside-tap dismissal.

## Open items

- The fix editor of a failed file waits for a phone check of its marked line and its no-wrap view.
- The physical keyboard behaviour waits for an emulator or a device to drive it.
- The reorder drop that cancels on a moving row edge waits for a phone check.
- The top pull that a reverse closes waits for a phone check with the keyboard up.
- The picker swap of a chapter and its rows waits for a phone check of its tick ladder.
