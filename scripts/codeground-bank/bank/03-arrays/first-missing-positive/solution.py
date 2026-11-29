def solve(nums):
    a = nums
    n = len(a)
    for i in range(n):
        v = a[i]
        while 1 <= v <= n and a[v - 1] != v:
            a[i], a[v - 1] = a[v - 1], v
            v = a[i]
    for i in range(n):
        if a[i] != i + 1:
            return i + 1
    return n + 1
