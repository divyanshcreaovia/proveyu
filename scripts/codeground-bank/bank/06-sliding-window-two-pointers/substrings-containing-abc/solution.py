def solve(s):
    last = {"a": -1, "b": -1, "c": -1}
    total = 0
    for i, ch in enumerate(s):
        last[ch] = i
        m = min(last["a"], last["b"], last["c"])
        total += m + 1
    return total
