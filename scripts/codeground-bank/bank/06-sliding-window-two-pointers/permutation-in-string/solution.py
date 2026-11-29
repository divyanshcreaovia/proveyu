def solve(s1, s2):
    m, n = len(s1), len(s2)
    if m > n:
        return False
    need = [0] * 26
    for ch in s1:
        need[ord(ch) - 97] += 1
    have = [0] * 26
    for ch in s2[:m]:
        have[ord(ch) - 97] += 1
    diff = sum(1 for c in range(26) if need[c] != have[c])
    if diff == 0:
        return True
    for i in range(m, n):
        a = ord(s2[i]) - 97
        if have[a] == need[a]:
            diff += 1
        have[a] += 1
        if have[a] == need[a]:
            diff -= 1
        b = ord(s2[i - m]) - 97
        if have[b] == need[b]:
            diff += 1
        have[b] -= 1
        if have[b] == need[b]:
            diff -= 1
        if diff == 0:
            return True
    return False
