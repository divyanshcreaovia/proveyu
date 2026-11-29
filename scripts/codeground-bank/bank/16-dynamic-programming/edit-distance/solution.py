def solve(a, b):
    if len(a) < len(b):
        a, b = b, a
    m = len(b)
    prev = list(range(m + 1))
    for i, ca in enumerate(a, 1):
        cur = [i] * (m + 1)
        for j in range(1, m + 1):
            if ca == b[j - 1]:
                cur[j] = prev[j - 1]
            else:
                x = prev[j - 1]
                if prev[j] < x:
                    x = prev[j]
                if cur[j - 1] < x:
                    x = cur[j - 1]
                cur[j] = x + 1
        prev = cur
    return prev[m]
