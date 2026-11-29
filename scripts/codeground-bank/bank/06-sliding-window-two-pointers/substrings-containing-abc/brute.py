def solve(s):
    n = len(s)
    count = 0
    for i in range(n):
        seen = set()
        for j in range(i, n):
            seen.add(s[j])
            if len(seen) == 3:
                count += 1
    return count
