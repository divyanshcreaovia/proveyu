def solve(l1, l2):
    def value(node):
        digits = []
        while node:
            digits.append(str(node.val))
            node = node.next
        return int("".join(reversed(digits)))

    dummy = tail = ListNode()
    for ch in reversed(str(value(l1) + value(l2))):
        tail.next = ListNode(int(ch))
        tail = tail.next
    return dummy.next
