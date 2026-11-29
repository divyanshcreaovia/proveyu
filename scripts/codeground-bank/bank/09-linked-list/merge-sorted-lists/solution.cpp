ListNode* solve(ListNode* l1, ListNode* l2) {
    ListNode dummy(0);
    ListNode* t = &dummy;
    while (l1 && l2) {
        ListNode*& s = (l1->val <= l2->val) ? l1 : l2;
        t->next = s; t = s; s = s->next;
    }
    t->next = l1 ? l1 : l2;
    return dummy.next;
}
