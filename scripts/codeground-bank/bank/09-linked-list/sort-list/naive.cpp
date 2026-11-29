ListNode* solve(ListNode* head) {
    ListNode dummy(0);
    while (head) {
        ListNode* nxt = head->next;
        ListNode* p = &dummy;
        while (p->next && p->next->val <= head->val) p = p->next;
        head->next = p->next;
        p->next = head;
        head = nxt;
    }
    return dummy.next;
}
