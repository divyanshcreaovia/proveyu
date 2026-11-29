def solve(s):
    INT_MAX, INT_MIN = 2 ** 31 - 1, -2 ** 31
    i, n = 0, len(s)
    while i < n and s[i] == " ":
        i += 1
    sign = 1
    if i < n and s[i] in "+-":
        if s[i] == "-":
            sign = -1
        i += 1
    value = 0
    while i < n and "0" <= s[i] <= "9":
        value = value * 10 + ord(s[i]) - 48
        if value > INT_MAX + 1:
            value = INT_MAX + 1
        i += 1
    value *= sign
    return max(INT_MIN, min(INT_MAX, value))
