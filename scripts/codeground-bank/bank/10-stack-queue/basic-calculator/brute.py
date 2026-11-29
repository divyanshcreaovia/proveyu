def solve(s):
    # recursive descent: expr := ['-'] term (('+' | '-') term)*,  term := number | '(' expr ')'
    t = s.replace(" ", "")
    pos = [0]

    def expr():
        neg = False
        if t[pos[0]] == "-":
            neg = True
            pos[0] += 1
        v = term()
        if neg:
            v = -v
        while pos[0] < len(t) and t[pos[0]] in "+-":
            op = t[pos[0]]
            pos[0] += 1
            w = term()
            v = v + w if op == "+" else v - w
        return v

    def term():
        if t[pos[0]] == "(":
            pos[0] += 1
            v = expr()
            pos[0] += 1  # ')'
            return v
        j = pos[0]
        while pos[0] < len(t) and t[pos[0]].isdigit():
            pos[0] += 1
        return int(t[j:pos[0]])

    v = expr()
    assert pos[0] == len(t)
    return v
