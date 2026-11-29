def solve(s1, s2):
    m = len(s1)
    target = sorted(s1)
    return any(sorted(s2[i:i + m]) == target for i in range(len(s2) - m + 1))
