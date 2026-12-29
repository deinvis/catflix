import io

p = 'app/src/main/java/com/catflix/ui/details/MediaDetailsScreen.kt'
s = io.open(p, encoding='utf-8').read()

# The exact old string
old_text = '    }\n}\n\n@Composable\nprivate fun EpisodeActionRow('

# New text - just add credits display
new_text = '    }\n}\n@Composable\nprivate fun EpisodeActionRow(\n    val allCredits = mutableListOf<String>()\n    if (directors.isNotEmpty()) {\n        allCredits.add(\"Direcao\" + directors.joinToString(\",\"))\n    }\n    if (writers.isNotEmpty()) {\n        allCredits.add(\"Roteiro\" + writers.joinToString(\",\"))\n    }\n\n    Text(\n        text = stringResource(R.string.details_cast_and_crew),\n        style = AppTypography.titleMedium,\n        color = TextPrimary,\n    )\n'

if old_text in s:
    new_s = s.replace(old_text, new_text)
    io.open(p, 'w', encoding='utf-8', newline='\n').write(new_s)
    print('Success: credits added')
else:
    print('old_text not found')