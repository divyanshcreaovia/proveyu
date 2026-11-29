from collections import deque


def solve(beginWord, endWord, wordList):
    words = set(wordList)
    if endWord not in words:
        return 0
    L = len(beginWord)
    buckets = {}
    for w in words:
        for i in range(L):
            buckets.setdefault(w[:i] + '*' + w[i + 1:], []).append(w)
    dist = {beginWord: 1}
    q = deque([beginWord])
    while q:
        w = q.popleft()
        d = dist[w]
        for i in range(L):
            key = w[:i] + '*' + w[i + 1:]
            group = buckets.pop(key, None)
            if not group:
                continue
            for v in group:
                if v not in dist:
                    if v == endWord:
                        return d + 1
                    dist[v] = d + 1
                    q.append(v)
    return 0
