def solve(s):
    # dp[j] = longest palindromic subsequence of s[i..j], filled for i from right to left
    n = len(s)
    dp = [0] * n
    for i in range(n - 1, -1, -1):
        dp[i] = 1
        prev = 0  # value of s[i+1..j-1] (the previous row)
        ci = s[i]
        for j in range(i + 1, n):
            tmp = dp[j]
            if s[j] == ci:
                dp[j] = prev + 2
            elif dp[j - 1] > tmp:
                dp[j] = dp[j - 1]
            prev = tmp
    return dp[n - 1]
