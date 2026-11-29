def solve(head):
    slow = fast = head
    while fast and fast.next:
        slow, fast = slow.next, fast.next.next
        if slow is fast:
            p, i = head, 0
            while p is not slow:
                p, slow, i = p.next, slow.next, i + 1
            return i
    return -1
