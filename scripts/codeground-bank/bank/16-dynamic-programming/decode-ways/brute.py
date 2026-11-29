def solve(s):
    codes = set(str(i) for i in range(1, 27))
    memo = {}

    def count(i):  # decodings of s[i:], trying a one- and a two-digit code
        if i == len(s):
            return 1
        if i not in memo:
            memo[i] = sum(count(i + L) for L in (1, 2) if i + L <= len(s) and s[i:i + L] in codes)
        return memo[i]

    return count(0)
