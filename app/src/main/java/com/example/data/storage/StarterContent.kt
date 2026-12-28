package com.example.data.storage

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
