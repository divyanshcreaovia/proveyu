def solve(citations):
    best = 0
    for h in range(len(citations) + 1):
        if sum(1 for c in citations if c >= h) >= h:
            best = h
    return best
