# School Manager

Offline Android app for school vocabulary. Subjects, chapters, words, translations and notes form a hierarchy, with tests and saved success rates.

- Android 11 or newer
- Download the APK from [Releases](https://github.com/litoj/SchoolManager/releases)

## Screenshots

<img width="360" alt="new-item-palette" src="https://github.com/user-attachments/assets/2660803c-4d42-44a7-ab9b-6c07fb115028" /> <img width="360" alt="word-creator" src="https://github.com/user-attachments/assets/5ce61d60-bc06-434e-9a28-e5539f13035f" />

<img width="360" alt="subjects" src="https://github.com/user-attachments/assets/e4e5e76a-de62-44bd-a8a8-16acdf2bb77b" />  <img width="360" alt="chapter" src="https://github.com/user-attachments/assets/935e53ee-876a-466e-a726-6a07d83201e7" />

<img width="360" alt="selection" src="https://github.com/user-attachments/assets/de93aa2a-0b02-4236-a7da-3369f53c8855" /> <img width="360" alt="search" src="https://github.com/user-attachments/assets/1454e91d-9cd9-4db7-82a8-34b87d9e07aa" />

<img width="360" alt="test-setup" src="https://github.com/user-attachments/assets/619a17fa-5679-4fb3-a719-403c9980ccbf" /> <img width="360" alt="test-run" src="https://github.com/user-attachments/assets/ac6ae133-7134-4052-90ae-6c9c12959fa6" />
<img width="360" alt="test-results" src="https://github.com/user-attachments/assets/5fdb9ef0-6cb2-404f-bbb5-943ae227d8b0" />

<img width="360" alt="settings" src="https://github.com/user-attachments/assets/43413206-199a-4f3c-8abf-9725ab9c5674" /> <img width="360" alt="help" src="https://github.com/user-attachments/assets/638a0c1a-0209-436b-bed9-f945c28764e1" />

## Beyond the basics

The in-app Help covers the standard workflow. These features are easy to miss.

### Browsing

- Swipe left or right to move between sibling containers.
- Tap a breadcrumb part to jump back to that container.
- Pull down at the top of a list to open the search field.
- The More menu starts a selection with the first row. Tap a row number to toggle another.
- Long-press and drag a row in a browse list to reorder it.
- A container remembers its sort and view on return, and swipes follow that order.

### Searching

- The filter icon builds a search by type, compared field and condition.
- A plain filter stays plain text, so no markers appear for the common case.
- The info strip names the active filter and the result count.
- The written query stays editable, and the help page lists short examples.
- In search results, Go to location sits on the selection strip.

### Display

- Tap a word to switch between the word and its translations.
- A second tap within the window flips the whole list to that word's side.
- The double-tap window is configurable. Zero turns the group flip off.
- The colour band marks success. Blue is untested, red is weak, green is strong.
- A description above the display limit collapses to an info icon. Tap it to read the full text.

### References

- A reference shows one word in another container without a copy.
- The Create reference action prepares the selected rows. Open the target and press Paste.
- Chapters cannot be referenced.
- The link icon opens the original container. With several containers, the app asks for one.
- Editing a shared word asks which references follow the change.

### Stored swap

- The Flip action swaps the stored word and its translations.
- The conflict dialog lists rows that reach outside the selection. Keep, copy or drop each one.

### Sorting

- The sort menu orders by alphabet, success rate, name length, manual position or test priority.
- Priority puts weak and rarely tested rows first.

### Keyboard

- Search: Enter runs the query.
- New word: Enter moves from the name to the translations. The last translation saves the word and opens a fresh word popup.
- Note: Enter on the name moves to the description.
- Subject or chapter: Enter in the name saves it.
- Test: Enter moves to the next answer. The last answer hides the keyboard.

### Tests

- Duration is per item. The timer runs for the number of tested items times the duration.
- Identical translation sets merge into one prompt with a labeled answer count. A repeated answer passes only once.
- The Make tests by success rate setting picks the rows that the priority sort puts first.
- The source picker has a select-all button in the top corner.
- Requiring every name variant gives each variant its own answer field and multiplies its time by 1.5 per added variant.
- A word scores once regardless of its variants, while different synonyms each get their own result.
- A prompt shows only the first line of the tested word's description.

Development: [DEVELOPMENT.md](DEVELOPMENT.md).
