def solve(head):
    slow = fast = head
    while fast and fast.next:
        slow, fast = slow.next, fast.next.next
        if slow is fast:
            n, p = 1, slow.next
            while p is not slow:
                p, n = p.next, n + 1
            return n
    return 0
