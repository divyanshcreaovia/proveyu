def solve(beginWord, endWord, wordList):
    def close(a, b):
        return sum(x != y for x, y in zip(a, b)) == 1

    level, seen, steps = [beginWord], {beginWord}, 1
    while level:
        if endWord in level:
            return steps
        nxt = []
        for w in level:
            for v in wordList:
                if v not in seen and close(w, v):
                    seen.add(v)
                    nxt.append(v)
        level, steps = nxt, steps + 1
    return 0
