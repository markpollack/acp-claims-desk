import claim from 'app/entities/claim/claim.reducer';
import claimNote from 'app/entities/claim-note/claim-note.reducer';
import conversation from 'app/entities/conversation/conversation.reducer';
import coverage from 'app/entities/coverage/coverage.reducer';
import evidence from 'app/entities/evidence/evidence.reducer';
import policy from 'app/entities/policy/policy.reducer';
import policyHolder from 'app/entities/policy-holder/policy-holder.reducer';
/* jhipster-needle-add-reducer-import - JHipster will add reducer here */

const entitiesReducers = {
  policyHolder,
  policy,
  coverage,
  claim,
  evidence,
  claimNote,
  conversation,
  // jhipster-needle-add-reducer-combine - JHipster will add reducer here
};

export default entitiesReducers;
