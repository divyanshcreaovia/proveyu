def solve(arr):
    total = 0
    n = len(arr)
    for i in range(n):
        for j in range(i, n):
            total += min(arr[i:j + 1])
    return total % (10**9 + 7)
