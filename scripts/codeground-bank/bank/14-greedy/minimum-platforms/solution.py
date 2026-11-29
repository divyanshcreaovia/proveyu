def solve(arrival, departure):
    a = sorted(arrival)
    d = sorted(departure)
    n = len(a)
    best = cur = 0
    j = 0
    for i in range(n):
        while d[j] < a[i]:
            j += 1
            cur -= 1
        cur += 1
        if cur > best:
            best = cur
    return best
