import io
p = 'app/src/main/java/com/catflix/ui/live/LiveScreen.kt'
s = io.open(p, encoding='utf-8').read()
terms = ['portrait', 'landscape', 'mini player', 'navbar', 'scroll']
for term in terms:
    count = s.count(term)
    print(f'"{term}": {count} occurrences')