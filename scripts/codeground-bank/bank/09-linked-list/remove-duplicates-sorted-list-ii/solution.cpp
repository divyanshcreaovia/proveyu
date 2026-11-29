ListNode* solve(ListNode* head) {
    ListNode dummy(0);
    ListNode* t = &dummy;
    ListNode* p = head;
    while (p) {
        ListNode* q = p;
        int cnt = 0;
        while (q && q->val == p->val) { q = q->next; cnt++; }
        if (cnt == 1) { t->next = p; t = p; }
        p = q;
    }
    t->next = nullptr;
    return dummy.next;
}
