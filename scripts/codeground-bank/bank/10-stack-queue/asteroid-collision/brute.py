def solve(asteroids):
    a = list(asteroids)
    while True:
        for i in range(len(a) - 1):
            if a[i] > 0 and a[i + 1] < 0:
                l, r = a[i], -a[i + 1]
                a[i:i + 2] = [] if l == r else ([a[i]] if l > r else [a[i + 1]])
                break
        else:
            return a
