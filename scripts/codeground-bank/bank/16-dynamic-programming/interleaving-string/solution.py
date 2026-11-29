def solve(s1, s2, s3):
    n, m = len(s1), len(s2)
    if n + m != len(s3):
        return False
    # dp[j]: the first i letters of s1 and the first j of s2 can make the first i + j letters of s3
    dp = [False] * (m + 1)
    dp[0] = True
    for j in range(1, m + 1):
        dp[j] = dp[j - 1] and s2[j - 1] == s3[j - 1]
    for i in range(1, n + 1):
        dp[0] = dp[0] and s1[i - 1] == s3[i - 1]
        for j in range(1, m + 1):
            c = s3[i + j - 1]
            dp[j] = (dp[j] and s1[i - 1] == c) or (dp[j - 1] and s2[j - 1] == c)
    return dp[m]
