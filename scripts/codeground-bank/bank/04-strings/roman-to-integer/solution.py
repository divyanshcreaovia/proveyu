def solve(s):
    value = {"I": 1, "V": 5, "X": 10, "L": 50, "C": 100, "D": 500, "M": 1000}
    total = 0
    for i, c in enumerate(s):
        if i + 1 < len(s) and value[c] < value[s[i + 1]]:
            total -= value[c]
        else:
            total += value[c]
    return total
