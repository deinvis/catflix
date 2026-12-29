import io

p = 'app/src/main/java/com/catflix/ui/details/MediaDetailsScreen.kt'
s = io.open(p, encoding='utf-8').read()
lines = s.split('\n')

# The old text to find (exact)
old_text = '    }\n}\n\n@Composable\nprivate fun EpisodeActionRow('
# The new text
new_text = '    }\\n\\n/** Section displaying directors, writers, producers, cinematographers and editors as chips. */\\n@Composable\\nprivate fun CreditsSection(\\n    directors: List<String>,\\n    writers: List<String>,\\n    producers: List<String>,\\n    cinematographers: List<String>,\\n    editors: List<String>,\\n    onRoleClick: (String, String) -> Unit\\n) {\\n    val allCredits = mutableListOf<Triple<String, String, Int>>();\\n    if (directors.isNotEmpty()) {\\n        allCredits.add(Triple(\"Direcao\", \"director\", directors.size));\\n    }\\n    if (writers.isNotEmpty()) {\\n        allCredits.add(Triple(\"Roteiro\", \"writer\", writers.size));\\n    }\\n    if (producers.isNotEmpty()) {\\n        allCredits.add(Triple(\"Producao\", \"producer\", producers.size));\\n    }\\n    if (cinematographers.isNotEmpty()) {\\n        allCredits.add(Triple(\"Cinematografia\", \"cinematographer\", cinematographers.size));\\n    }\\n    if (editors.isNotEmpty()) {\\n        allCredits.add(Triple(\"Edicao\", \"editor\", editors.size));\\n    }\\n\\n    if (allCredits.isEmpty()) return\\n\\n    Column(modifier = Modifier.fillMaxWidth()) {\\n        Text(\\n            text = stringResource(R.string.details_cast_and_crew),\\n            style = AppTypography.titleMedium,\\n            color = TextPrimary,\\n            modifier = Modifier\\n                .padding(horizontal = Dimens.spacing16)\\n                .padding(bottom = Dimens.spacing8)\\n                .semantics { heading() }\\n        )\\n\\n        LazyRow(\\n            contentPadding = PaddingValues(horizontal = Dimens.spacing16),\\n            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),\\n            modifier = Modifier.fillMaxWidth()\\n        ) {\\n            items(allCredits, key = { it.second }) { (label, role, count) ->\\n                Chip(\\n                    modifier = Modifier.padding(vertical = 4.dp),\\n                    text = if (count > 0) {\\n                        Text(label, color = TextPrimary)\\n                    } else {\\n                        Text(label, color = TextTertiary)\\n                    },\\n                    onClick = { onRoleClick(role, label) },\\n                    style = ChipStyle.Filled\\n                )\\n            }\\n        }\\n    }\\n}'

# Check if old_text exists
if old_text in s:
    new_s = s.replace(old_text, new_text)
    io.open(p, 'w', encoding='utf-8', newline='\n').write(new_s)
    print('Success: replaced')
else:
    print('old_text not found')
    # Show surrounding lines
    for i in range(4982, 4992):
        if i < len(lines):
            print(f'{i+1}: {repr(lines[i])}')