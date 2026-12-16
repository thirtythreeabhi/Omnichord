# Pending changes

- Transpose should shift the pitch/frequency produced by each chord while keeping its UI label unchanged. For example, with transpose at +2, the control labeled C should sound a D chord but continue to display C. Apply this consistently to chord displays and playback.

- Add locally saved songs with a song name and chord list only; no artist field or other metadata. Make saved songs available offline and allow adding, editing, and deleting them.
- When viewing a song, provide a playable filtered chord board showing only the chords needed for that song, with a way to return to the full board. Allow chords to be selected from the existing board. The desired handling of chord order and repetitions remains to be decided.
- Support bulk song import by pasting AI-generated JSON. Validate the data and chord names, show recognized songs and actionable errors before saving. Provide a control to copy the JSON schema alone, so it can be given to an AI; do not include a prompt or extra text in the copied content.
