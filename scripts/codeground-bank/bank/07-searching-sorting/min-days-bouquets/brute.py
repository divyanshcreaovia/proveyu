def solve(bloomDay, m, k):
    n = len(bloomDay)
    for day in sorted(set(bloomDay)):
        made, i = 0, 0
        while i + k <= n:
            if all(b <= day for b in bloomDay[i:i + k]):
                made += 1
                i += k
            else:
                i += 1
        if made >= m:
            return day
    return -1
