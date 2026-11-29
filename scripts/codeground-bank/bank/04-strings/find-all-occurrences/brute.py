def solve(text, pattern):
    out = [i for i in range(len(text) - len(pattern) + 1) if text[i:i + len(pattern)] == pattern]
    return out or [-1]
