def solve(nums, k):
    # best[j][i]: smallest largest sum when the first i values form j parts
    n = len(nums)
    pre = [0]
    for x in nums:
        pre.append(pre[-1] + x)
    INF = float("inf")
    best = [[INF] * (n + 1) for _ in range(k + 1)]
    best[0][0] = 0
    for j in range(1, k + 1):
        for i in range(1, n + 1):
            for p in range(j - 1, i):
                best[j][i] = min(best[j][i], max(best[j - 1][p], pre[i] - pre[p]))
    return best[k][n]
