def solve(coins, amount):
    dp = [0] * (amount + 1)  # dp[s]: combinations of the coins so far that make s
    dp[0] = 1
    for c in coins:  # coins on the outside: each combination is built in one order only
        for s in range(c, amount + 1):
            dp[s] += dp[s - c]
    return dp[amount]
