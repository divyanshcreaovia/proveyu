def solve(s, wordDict):
    words = set(wordDict)
    longest = max(len(w) for w in words)
    n = len(s)
    ok = [False] * (n + 1)  # ok[i]: s[:i] can be split
    ok[0] = True
    for i in range(1, n + 1):
        for j in range(max(0, i - longest), i):
            if ok[j] and s[j:i] in words:
                ok[i] = True
                break
    return ok[n]
