import React from 'react';

import MenuItem from 'app/shared/layout/menus/menu-item';

const EntitiesMenu = () => {
  return (
    <>
      {/* prettier-ignore */}
      <MenuItem icon="asterisk" to="/policy-holder">
        Policy Holder
      </MenuItem>
      <MenuItem icon="asterisk" to="/policy">
        Policy
      </MenuItem>
      <MenuItem icon="asterisk" to="/coverage">
        Coverage
      </MenuItem>
      <MenuItem icon="asterisk" to="/claim">
        Claim
      </MenuItem>
      <MenuItem icon="asterisk" to="/evidence">
        Evidence
      </MenuItem>
      <MenuItem icon="asterisk" to="/claim-note">
        Claim Note
      </MenuItem>
      <MenuItem icon="asterisk" to="/conversation">
        Conversation
      </MenuItem>
      {/* jhipster-needle-add-entity-to-menu - JHipster will add entities to the menu here */}
    </>
  );
};

export default EntitiesMenu;
