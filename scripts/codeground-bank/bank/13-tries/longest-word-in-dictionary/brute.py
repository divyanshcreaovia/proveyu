def solve(words):
    ws = set(words)
    ok = [w for w in ws if all(w[:i] in ws for i in range(1, len(w)))]
    if not ok:
        return ""
    return min(ok, key=lambda w: (-len(w), w))
