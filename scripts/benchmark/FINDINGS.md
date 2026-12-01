# Benchmark findings

## Idle CPU with the embedded terminal

The embedded terminal was the only Nishi scenario whose median idle CPU exceeded 1%. The core editor used 2.5% of one logical CPU in both themes, with peaks of 3.5% in Night and 2.7% in Day across the five trial averages. Bash rounded to 0.0% in both themes. The workspace without the terminal had a median idle CPU of 0.2% in both themes.

These samples locate the idle work in the editor process. A thread trace would be needed to attribute it to a particular timer, redraw, or other operation. [Process samples and environment](results/)
