package com.example.data.storage

data class StarterNote(
    val relativePath: String,
    val content: String,
    val isPinned: Boolean = false
)

data class StarterSnippet(
    val id: String,
    val name: String,
    val description: String,
    val fileName: String,
    val cssContent: String,
    val isEnabled: Boolean,
    val sortOrder: Int
)

object StarterContent {

    val notes = listOf(
        StarterNote(
            relativePath = "Welcome to EmberVault.md",
            isPinned = true,
            content = """
                ---
                tags: [guide, vault]
                created: 2026-12-23
                ---
                # Welcome to EmberVault

                Your quiet, warm-parchment **Markdown knowledge vault**. Every note lives as a plain `.md` file inside local storage and weaves together through `[[wikilinks]]`.

                > [!NOTE] Your Second Brain, Local First
                > Tap any highlighted link like [[Bidirectional Links]], [[Graph View Guide]], or [[Custom CSS Studio]] to jump straight across your vault. Try switching to **Write** mode above to edit the raw Markdown.

                ## Start Exploring

                - [x] Read how [[Bidirectional Links]] build backlinks automatically
                - [ ] Open the **Graph View** from the sidebar to drag and zoom nodes
                - [ ] Toggle a style in [[Custom CSS Studio]] and watch this preview transform
                - [ ] Connect a backup directory via [[Local Folder Sync]]

                ## What Lives in This Vault

                | Feature | Purpose | Status |
                | --- | --- | --- |
                | Plain `.md` Files | Portable local storage with zero lock-in | Active |
                | Backlinks & Mentions | Automatic inbound link & unlinked text discovery | Active |
                | CSS Snippet Library | Real stylesheets applied to Markdown previews | Active |
                | SAF Folder Sync | Zero-permission local folder sync picker | Ready |

                Check out [[Morning Reading Notes]] or [[Espresso Brew Journal]] for examples of everyday notes connected to #ideas and #writing.
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Guides/Bidirectional Links.md",
            content = """
                # Bidirectional Links

                EmberVault treats links as first-class connections. Whenever you write `[[Another Note]]`, the vault indexes both the outgoing link and the reverse **Backlink** automatically.

                ## Link Syntax Examples

                - Standard link: [[Welcome to EmberVault]]
                - Aliased link: [[Graph View Guide|explore the knowledge map]]
                - Unresolved idea (dashed terracotta): [[Future Book List]]

                > [!TIP] Unlinked Mentions
                > Open the **Backlinks** sheet inside any note to discover plain-text mentions of that note's title across your vault — and wrap them into `[[links]]` in one tap.

                Related: [[Local Folder Sync]] and [[Evergreen Note Habit]] #pkm #linking
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Guides/Graph View Guide.md",
            content = """
                # Graph View Guide

                The **Graph View** turns your notes into a living constellation powered by a force-directed physics layout.

                ## Gestures & Controls

                - **Pinch & Pan**: Zoom smoothly across dense clusters or drift across distant topics.
                - **Drag Any Node**: Pull notes apart — connected neighbors follow on elastic springs.
                - **Tap a Node**: Highlight its immediate neighborhood and peek its summary.
                - **Double-Tap**: Jump straight into editing that note.

                Switch between **Global** and **Local** graphs to inspect either your entire vault or the immediate neighborhood around [[Welcome to EmberVault]] or [[Evergreen Note Habit]].

                Also see [[Bidirectional Links]] and [[Custom CSS Studio]]. #pkm #graph
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Guides/Custom CSS Studio.md",
            content = """
                # Custom CSS Studio

                Preview mode evaluates real CSS snippets right inside your local vault—no restarts, no network calls.

                ```css
                /* Example: Warm editorial headings */
                h1, h2 {
                  color: #A84A1A;
                  letter-spacing: -0.01em;
                }
                ```

                ## Available Theme Variables

                - `--bg-primary` — warm parchment paper canvas (`#FBF8F3`)
                - `--bg-surface` — soft alabaster drawer (`#F4EFE6`)
                - `--accent-amber` — burnt sienna accent (`#A84A1A`)
                - `--accent-copper` — warm ochre tags and callouts (`#B86B1F`)
                - `--font-serif`, `--font-sans`, `--font-mono`

                > [!WARNING] CSS Snippets Are Layered
                > Snippets run in list order after the base theme, so you can toggle individual styles on and off cleanly.

                Linked from [[Welcome to EmberVault]] and [[Morning Reading Notes]]. #design #css
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Guides/Local Folder Sync.md",
            content = """
                # Local Folder Sync

                Your notes stay safe inside EmberVault's private storage **and** can synchronize with any local directory you choose using Android's folder picker.

                ## Sync Modes

                1. **Merge Newest**: Keeps the most recently modified version of each `.md` file.
                2. **Push to Folder**: Mirrors changes from your private vault outward.
                3. **Pull from Folder**: Brings external edits back into your vault and rebuilds links.

                > [!NOTE] Zero Broad Permissions
                > Sync uses Android's Storage Access Framework, keeping access strictly limited to the single folder you pick.

                Back to [[Welcome to EmberVault]] · [[Bidirectional Links]] #sync #privacy
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Notes/Evergreen Note Habit.md",
            content = """
                # Evergreen Note Habit

                Write notes as modular building blocks that gain value over time instead of fading inside chronological feeds.

                - Keep titles crisp and declarative so [[Bidirectional Links]] read naturally in sentences.
                - Connect every new thought to at least one existing note like [[Morning Reading Notes]].
                - Revisit unlinked mentions once a week to strengthen the constellation in [[Graph View Guide]].

                > [!TIP] Small Ideas Compound
                > Three linked paragraphs today often spark an entire essay six months later.

                #pkm #ideas #writing
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Notes/Morning Reading Notes.md",
            content = """
                # Morning Reading Notes

                A calm archive of passages worth remembering over a dark pour-over.

                > Simplicity is about subtracting the obvious and adding the meaningful.

                Today's reflections connect closely to [[Evergreen Note Habit]] and my notes inside [[Espresso Brew Journal]]. Notice how nice serif headings look when styled via [[Custom CSS Studio]].

                - [x] Highlight favorite quotes
                - [ ] Flesh out an atomic note on attention and craft

                #reading #writing #ideas
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Notes/Espresso Brew Journal.md",
            content = """
                # Espresso Brew Journal

                Tracking dial-in experiments for warm, syrupy morning shots.

                | Bean | Dose | Yield | Time | Notes |
                | --- | --- | --- | --- | --- |
                | Ethiopian Guji | 18.0g | 38g | 29s | Honey, toasted almond |
                | Colombia Huila | 18.5g | 36g | 27s | Dark cocoa, amber caramel |

                Best paired with quiet journaling in [[Morning Reading Notes]] and tending my vault from [[Welcome to EmberVault]].

                #espresso #journal
            """.trimIndent()
        )
    )

    val snippets = listOf(
        StarterSnippet(
            id = "snippet_editorial_amber",
            name = "Editorial Sienna Headings",
            description = "Warm burnt-sienna H1/H2 headers with subtle stone hairlines.",
            fileName = "editorial-amber-headings.css",
            isEnabled = false,
            sortOrder = 0,
            cssContent = """
                h1 {
                  color: #8C3B13;
                  font-weight: 700;
                  border-bottom: 1px solid rgba(168, 74, 26, 0.28);
                  padding-bottom: 6px;
                }
                h2 {
                  color: #A84A1A;
                  letter-spacing: -0.2px;
                }
                h3 {
                  color: #B86B1F;
                }
            """.trimIndent()
        ),
        StarterSnippet(
            id = "snippet_vintage_quotes",
            name = "Vintage Literary Quotes",
            description = "Serif italic blockquotes with soft alabaster tint.",
            fileName = "vintage-quotes.css",
            isEnabled = false,
            sortOrder = 1,
            cssContent = """
                blockquote {
                  font-family: var(--font-serif);
                  font-style: italic;
                  font-size: 16.5px;
                  border-left: 3px solid #A84A1A;
                  background: rgba(168, 74, 26, 0.07);
                  padding: 14px 18px;
                }
            """.trimIndent()
        ),
        StarterSnippet(
            id = "snippet_glow_callouts",
            name = "Parchment Callout Cards",
            description = "Soft apricot-linen gradient tint and burnt-sienna accent border.",
            fileName = "candlelit-callouts.css",
            isEnabled = false,
            sortOrder = 2,
            cssContent = """
                .callout {
                  background: linear-gradient(135deg, #F6EBDC 0%, #F1E4D2 100%);
                  border: 1px solid rgba(168, 74, 26, 0.22);
                  border-left: 4px solid #A84A1A;
                }
                .callout-title {
                  letter-spacing: 0.8px;
                }
            """.trimIndent()
        ),
        StarterSnippet(
            id = "snippet_compact_prose",
            name = "Compact Reading Density",
            description = "Tighter vertical rhythm and line height for long reference notes.",
            fileName = "compact-prose.css",
            isEnabled = false,
            sortOrder = 3,
            cssContent = """
                :root {
                  --line-height: 1.48;
                }
                body {
                  font-size: 14.5px;
                }
                p { margin: 0.48em 0; }
                li { margin: 0.2em 0; }
            """.trimIndent()
        )
    )
}
