from collections import Counter


def solve(hand, groupSize):
    if len(hand) % groupSize:
        return False
    cnt = Counter(hand)
    for v in sorted(cnt):
        c = cnt[v]
        if c == 0:
            continue
        for w in range(v, v + groupSize):  # c groups start at v
            if cnt.get(w, 0) < c:
                return False
            cnt[w] -= c
    return True
