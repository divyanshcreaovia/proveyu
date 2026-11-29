def solve(s):
    # the longest palindromic prefix = the last value of the KMP table of s + "#" + reversed s
    t = s + "#" + s[::-1]
    f = [0] * len(t)
    k = 0
    for i in range(1, len(t)):
        while k and t[i] != t[k]:
            k = f[k - 1]
        if t[i] == t[k]:
            k += 1
        f[i] = k
    return s[f[-1]:][::-1] + s
