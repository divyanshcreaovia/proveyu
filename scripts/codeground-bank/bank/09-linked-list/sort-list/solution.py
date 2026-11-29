def solve(head):
    def merge(a, b):
        dummy = tail = ListNode()
        while a and b:
            if b.val < a.val:
                tail.next, b = b, b.next
            else:
                tail.next, a = a, a.next
            tail = tail.next
        tail.next = a or b
        return dummy.next

    def sort(node):
        if not node or not node.next:
            return node
        slow, fast = node, node.next
        while fast and fast.next:
            slow, fast = slow.next, fast.next.next
        right, slow.next = slow.next, None
        return merge(sort(node), sort(right))

    return sort(head)
