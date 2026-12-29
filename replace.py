import io

p = 'app/src/main/java/com/catflix/ui/details/MediaDetailsScreen.kt'
s = io.open(p, encoding='utf-8').read()

# The exact old string
old_text = '    }\n}\n\n@Composable\nprivate fun EpisodeActionRow('

# The new text - CreditsSection function
new_text = """    }

/** Section displaying directors, writers, producers, cinematographers and editors as chips. */
@Composable
private fun CreditsSection(
    directors: List<String>,
    writers: List<String>,
    producers: List<String>,
    cinematographers: List<String>,
    editors: List<String>,
    onRoleClick: (String, String) -> Unit
) {
    val allCredits = mutableListOf<Triple<String, String, Int>>()
    if (directors.isNotEmpty()) {
        allCredits.add(Triple("Direcao", "director", directors.size))
    }
    if (writers.isNotEmpty()) {
        allCredits.add(Triple("Roteiro", "writer", writers.size))
    }
    if (producers.isNotEmpty()) {
        allCredits.add(Triple("Producao", "producer", producers.size))
    }
    if (cinematographers.isNotEmpty()) {
        allCredits.add(Triple("Cinematografia", "cinematographer", cinematographers.size))
    }
    if (editors.isNotEmpty()) {
        allCredits.add(Triple("Edicao", "editor", editors.size))
    }

    if (allCredits.isEmpty()) return

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.details_cast_and_crew),
            style = AppTypography.titleMedium,
            color = TextPrimary,
            modifier = Modifier
                .padding(horizontal = Dimens.spacing16)
                .padding(bottom = Dimens.spacing8)
                .semantics { heading() }
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = Dimens.spacing16),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(allCredits, key = { it.second }) { (label, role, count) ->
                Chip(
                    modifier = Modifier.padding(vertical = 4.dp),
                    text = if (count > 0) {
                        Text(label, color = TextPrimary)
                    } else {
                        Text(label, color = TextTertiary)
                    },
                    onClick = { onRoleClick(role, label) },
                    style = ChipStyle.Filled
                )
            }
        }
    }
}

/@Composable
private fun EpisodeActionRow("""

if old_text in s:
    new_s = s.replace(old_text, new_text)
    io.open(p, 'w', encoding='utf-8', newline='\n').write(new_s)
    print('Success: CreditsSection added')
else:
    print('old_text not found')
    # Show what we have
    lines = s.split('\n')
    for i in range(4963, 4973):
        if i < len(lines):
            print(f'{i+1}: {repr(lines[i])}')