def solve(s):
    prev2, prev1 = 1, 1 if s[0] != "0" else 0  # decodings of s[:i - 1] and s[:i]
    for i in range(1, len(s)):
        cur = prev1 if s[i] != "0" else 0
        if s[i - 1] == "1" or (s[i - 1] == "2" and s[i] <= "6"):
            cur += prev2
        prev2, prev1 = prev1, cur
    return prev1
