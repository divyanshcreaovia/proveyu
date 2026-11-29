def solve(s, p):
    m, n = len(p), len(s)
    out = []
    if m > n:
        return out
    cnt = [0] * 26
    for ch in p:
        cnt[ord(ch) - 97] += 1
    for ch in s[:m]:
        cnt[ord(ch) - 97] -= 1
    bad = sum(1 for c in cnt if c != 0)
    if bad == 0:
        out.append(0)
    for i in range(m, n):
        a = ord(s[i]) - 97
        if cnt[a] == 0:
            bad += 1
        cnt[a] -= 1
        if cnt[a] == 0:
            bad -= 1
        b = ord(s[i - m]) - 97
        if cnt[b] == 0:
            bad += 1
        cnt[b] += 1
        if cnt[b] == 0:
            bad -= 1
        if bad == 0:
            out.append(i - m + 1)
    return out
