def solve(ops):
    stack, out = [], []
    for x in ops:
        if x:
            stack.append(x)
        else:
            out.append(stack.pop() if stack else -1)
    return out
