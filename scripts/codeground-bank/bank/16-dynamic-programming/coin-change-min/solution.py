def solve(coins, amount):
    INF = amount + 1
    dp = [0] + [INF] * amount
    for c in set(coins):
        for a in range(c, amount + 1):
            v = dp[a - c] + 1
            if v < dp[a]:
                dp[a] = v
    return dp[amount] if dp[amount] <= amount else -1
