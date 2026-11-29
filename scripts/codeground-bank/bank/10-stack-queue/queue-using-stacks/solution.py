def solve(ops):
    inbox, outbox, res = [], [], []
    for op in ops:
        k = op[0]
        if k == 1:
            inbox.append(op[1])
        elif k == 4:
            res.append(0 if inbox or outbox else 1)
        else:
            if not outbox:
                while inbox:
                    outbox.append(inbox.pop())
            res.append(outbox.pop() if k == 2 else outbox[-1])
    return res
