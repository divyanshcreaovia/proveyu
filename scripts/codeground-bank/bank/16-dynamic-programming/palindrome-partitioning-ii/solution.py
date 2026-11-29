def solve(s):
    n = len(s)
    # cut[i] = fewest pieces for s[:i]; grow every palindrome around each centre and relax its end
    cut = list(range(n + 1))
    for c in range(n):
        for l, r in ((c, c), (c, c + 1)):
            while l >= 0 and r < n and s[l] == s[r]:
                v = cut[l] + 1
                if v < cut[r + 1]:
                    cut[r + 1] = v
                l -= 1
                r += 1
    return cut[n] - 1
