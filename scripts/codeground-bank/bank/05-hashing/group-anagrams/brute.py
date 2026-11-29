from collections import Counter


def solve(words):
    groups = []                      # [letter counts, words]
    for w in words:
        c = Counter(w)
        for g in groups:
            if g[0] == c:
                g[1].append(w)
                break
        else:
            groups.append([c, [w]])
    return sorted(sorted(g[1]) for g in groups)
