def solve(s):
    # dp[j] = insertions that make s[i..j] a palindrome, for i from right to left
    n = len(s)
    dp = [0] * n
    for i in range(n - 2, -1, -1):
        prev = 0  # value of s[i+1..j-1]
        ci = s[i]
        for j in range(i + 1, n):
            tmp = dp[j]
            if s[j] == ci:
                dp[j] = prev
            else:
                left = dp[j - 1] if j - 1 > i else 0
                dp[j] = 1 + (tmp if tmp < left else left)
            prev = tmp
    return dp[n - 1]
