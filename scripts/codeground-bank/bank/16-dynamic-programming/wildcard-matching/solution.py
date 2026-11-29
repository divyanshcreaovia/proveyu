def solve(s, p):
    # greedy with backtracking to the last star (each star only ever needs to swallow more letters)
    n, m = len(s), len(p)
    i = j = 0
    star, mark = -1, 0
    while i < n:
        if j < m and (p[j] == "?" or p[j] == s[i]):
            i += 1
            j += 1
        elif j < m and p[j] == "*":
            star, mark = j, i
            j += 1
        elif star >= 0:
            mark += 1
            i, j = mark, star + 1
        else:
            return False
    while j < m and p[j] == "*":
        j += 1
    return j == m
